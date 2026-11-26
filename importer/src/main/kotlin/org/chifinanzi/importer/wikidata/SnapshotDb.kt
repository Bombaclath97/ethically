package org.chifinanzi.importer.wikidata

import org.chifinanzi.importer.ownership.RawEdge
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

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

    /** Main label (Italian first, then English), or null when the entity is not in the snapshot. */
    fun labelOrNull(id: Long): String? =
        query("SELECT text FROM label WHERE entity = ? AND alias = 0 ORDER BY lang = 'it' DESC LIMIT 1", id) {
            it.getString(1)
        }.firstOrNull()

    fun label(id: Long): String = labelOrNull(id) ?: "Q$id"

    fun description(id: Long): String? =
        query("SELECT text FROM description WHERE entity = ? ORDER BY lang = 'it' DESC LIMIT 1", id) {
            it.getString(1)
        }.firstOrNull()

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
