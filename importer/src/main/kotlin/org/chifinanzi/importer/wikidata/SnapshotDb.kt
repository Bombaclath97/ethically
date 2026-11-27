package org.chifinanzi.importer.wikidata

import org.chifinanzi.importer.ownership.RawEdge
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

/** Italian first, then English, then the language-neutral "mul" label. */
private const val LANG_PREFERENCE = "CASE lang WHEN 'it' THEN 0 WHEN 'en' THEN 1 ELSE 2 END"

/** Read access to the SQLite snapshot built by [Snapshot]. */
class SnapshotDb(
    path: Path,
) : AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:$path")

    /** Wikidata edges leaving [owned] (self-loops dropped). */
    fun edgesOf(owned: Long): List<RawEdge> =
        query("SELECT DISTINCT owner, prop, share, places FROM edge WHERE owned = ? AND owner != owned", owned) { rs ->
            val share = rs.getDouble(3).takeUnless { rs.wasNull() }
            val places =
                rs
                    .getString(4)
                    ?.split(' ')
                    ?.map(String::toLong)
                    ?.toSet()
                    .orEmpty()
            RawEdge(owned, rs.getLong(1), rs.getString(2), share, places)
        }

    /** Main label (Italian, then English, then "mul"), or null when the entity is not in the snapshot. */
    fun labelOrNull(id: Long): String? =
        query("SELECT text FROM label WHERE entity = ? AND alias = 0 ORDER BY $LANG_PREFERENCE LIMIT 1", id) {
            it.getString(1)
        }.firstOrNull()

    fun label(id: Long): String = labelOrNull(id) ?: "Q$id"

    fun description(id: Long): String? =
        query("SELECT text FROM description WHERE entity = ? ORDER BY $LANG_PREFERENCE LIMIT 1", id) {
            it.getString(1)
        }.firstOrNull()

    /** P452 industries of [id]. */
    fun industriesOf(id: Long): Set<Long> =
        query("SELECT industry FROM industry WHERE entity = ?", id) { it.getLong(1) }.toSet()

    /** Direct "subclass of" links between industries: class -> its direct superclasses. */
    fun industrySuperclasses(): Map<Long, Set<Long>> =
        query("SELECT class, superclass FROM industry_superclass") { it.getLong(1) to it.getLong(2) }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }

    fun <T> query(
        sql: String,
        vararg args: Any,
        map: (ResultSet) -> T,
    ): List<T> =
        db.prepareStatement(sql).use { ps ->
            args.forEachIndexed { i, a -> ps.setObject(i + 1, a) }
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(map(rs)) } }
        }

    override fun close() = db.close()
}
