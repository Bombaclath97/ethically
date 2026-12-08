// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.importer.wikidata

import io.github.bombaclath97.ethically.importer.ownership.RawEdge
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

/** Italian first, then English, then the language-neutral "mul" label. */
private const val LANG_PREFERENCE = "CASE lang WHEN 'it' THEN 0 WHEN 'en' THEN 1 ELSE 2 END"

/**
 * Metaclasses: an instance of one of these is a kind of thing, not an owner.
 * Not "juridical person" (Q155076): some real bodies are classified as such.
 */
private val NOT_OWNER_CLASSES =
    listOf(
        "Q28640", // profession
        "Q214339", // social role
        "Q1307214", // form of government
        "Q4164871", // position
        "Q10541491", // legal form
        "Q12737077", // occupation
        "Q17197366", // type of organization
        "Q19478619", // metaclass
        "Q21146257", // type
        "Q24017414", // second-order class
        "Q112872396", // type of educational institution
    )
private val NOT_OWNER_SQL = NOT_OWNER_CLASSES.joinToString(",") { it.removePrefix("Q") }

/** Read access to the SQLite snapshot built by [Snapshot]. */
class SnapshotDb(
    path: Path,
) : AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:$path")

    /**
     * True if [id] is a *kind* of thing rather than a thing: an instance of [NOT_OWNER_CLASSES].
     * Wikidata sometimes has these as P127 "owned by" (e.g. Expedia owned by Q891723 "public company",
     * an instance of "legal form"): they say what kind of owner, not who, and must not enter the chain.
     */
    fun isNotAnOwner(id: Long): Boolean =
        query("SELECT 1 FROM class WHERE entity = ? AND class IN ($NOT_OWNER_SQL) LIMIT 1", id) { true }.isNotEmpty()

    /** Wikidata edges leaving [owned] (self-loops and owners that are kinds of thing, see [isNotAnOwner], dropped). */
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
        }.filterNot { isNotAnOwner(it.owner) }

    /** Main label (Italian, then English, then "mul"), or null when the entity is not in the snapshot. */
    fun labelOrNull(id: Long): String? =
        query("SELECT text FROM label WHERE entity = ? AND alias = 0 ORDER BY $LANG_PREFERENCE LIMIT 1", id) {
            it.getString(1)
        }.firstOrNull()

    fun label(id: Long): String = labelOrNull(id) ?: "Q$id"

    /** Descriptions in every language of the snapshot (it, en, mul). */
    fun descriptions(id: Long): List<String> =
        query("SELECT text FROM description WHERE entity = ?", id) { it.getString(1) }

    fun description(id: Long): String? =
        query("SELECT text FROM description WHERE entity = ? ORDER BY $LANG_PREFERENCE LIMIT 1", id) {
            it.getString(1)
        }.firstOrNull()

    /** True if [id] is an instance of a business/company/enterprise/retail chain class (see ORG_ROOTS). */
    fun isCompany(id: Long): Boolean =
        query("SELECT 1 FROM class c JOIN org_class o ON o.class = c.class WHERE c.entity = ? LIMIT 1", id) { true }
            .isNotEmpty()

    /** P452 industries of [id]. */
    fun industriesOf(id: Long): Set<Long> =
        query("SELECT industry FROM industry WHERE entity = ?", id) { it.getLong(1) }.toSet()

    /** Direct "subclass of" links between industries: class -> its direct superclasses. */
    fun industrySuperclasses(): Map<Long, Set<Long>> =
        query("SELECT class, superclass FROM industry_superclass") { it.getLong(1) to it.getLong(2) }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }

    /** Every entity that is a kind of thing (see [isNotAnOwner]), for bulk work. */
    fun notOwners(): Set<Long> =
        query("SELECT DISTINCT entity FROM class WHERE class IN ($NOT_OWNER_SQL)") { it.getLong(1) }.toSet()

    /** Every entity [isCompany] is true for, for bulk work. */
    fun companies(): Set<Long> =
        query("SELECT DISTINCT c.entity FROM class c JOIN org_class o ON o.class = c.class") { it.getLong(1) }.toSet()

    /** Every entity that is a company or a brand (the resolver's "organization-like"), for bulk work. */
    fun companiesAndBrands(): Set<Long> = companies() + brands()

    /** Every entity that is a brand or trademark (or a subclass), for bulk work. */
    fun brands(): Set<Long> =
        query("SELECT DISTINCT c.entity FROM class c JOIN brand_class b ON b.class = c.class") { it.getLong(1) }.toSet()

    /** Main label of [id] in [lang], then English, then "mul"; null when it has none. */
    fun labelIn(
        id: Long,
        lang: String,
    ): String? =
        query(
            "SELECT text FROM label WHERE entity = ? AND alias = 0 " +
                "ORDER BY CASE lang WHEN ? THEN 0 WHEN 'en' THEN 1 ELSE 2 END LIMIT 1",
            id,
            lang,
        ) { it.getString(1) }.firstOrNull()

    /** Streams the rows of [sql] without collecting them: for full-table scans. */
    fun scan(
        sql: String,
        row: (ResultSet) -> Unit,
    ) = db.createStatement().use { st -> st.executeQuery(sql).use { rs -> while (rs.next()) row(rs) } }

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
