package org.chifinanzi.shared.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.chifinanzi.core.AppDatabase
import org.chifinanzi.core.Outcome
import org.chifinanzi.core.controlChain
import org.chifinanzi.core.lightOf
import org.chifinanzi.core.normalizeName
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.model.Company
import org.chifinanzi.shared.model.CriterionResult
import org.chifinanzi.shared.model.Finding
import org.chifinanzi.shared.model.Light
import org.chifinanzi.shared.model.LocalizedText

/** Thrown when the database was built for another version of the app. */
class IncompatibleDatabaseException(
    found: String?,
) : IllegalStateException("Database schema $found, the app reads ${AppDatabase.SCHEMA_VERSION}")

private class CriterionInfo(
    val id: String,
    val name: LocalizedText,
    val note: LocalizedText?,
)

private class FindingRow(
    val id: Long,
    val entity: Long,
    val criterion: String,
    val outcome: Outcome,
    val source: String,
)

/**
 * Verdicts from the database built by `importer app-db` (see [AppDatabase]). The control rules and the
 * criteria were applied by the importer: here the chain is walked up and the findings collected.
 */
class DatabaseVerdictRepository(
    private val db: SQLiteConnection,
) : VerdictRepository,
    AutoCloseable {
    // A connection is not thread-safe: every query runs on this single-threaded dispatcher.
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val meta: Map<String, String> =
        query("SELECT key, value FROM ${AppDatabase.META}") { it.getText(0) to it.getText(1) }.toMap()

    init {
        val version = meta[AppDatabase.Meta.SCHEMA_VERSION]
        if (version != AppDatabase.SCHEMA_VERSION.toString()) {
            db.close()
            throw IncompatibleDatabaseException(version)
        }
    }

    override val builtAt: String? = meta[AppDatabase.Meta.BUILT_AT]

    private val criteria: List<CriterionInfo> = loadCriteria()

    override suspend fun find(query: String): BrandVerdict? = withContext(dispatcher) { lookup(query) }

    private fun lookup(query: String): BrandVerdict? = brandNamed(query)?.let(::verdictFor)

    /** The best ranked entity with that name. */
    private fun brandNamed(name: String): Long? {
        val norm = normalizeName(name).ifEmpty { return null }
        return query("SELECT entity FROM ${AppDatabase.NAME} WHERE norm = ? ORDER BY rank LIMIT 1", listOf(norm)) {
            it.getLong(0)
        }.firstOrNull()
    }

    private fun verdictFor(brand: Long): BrandVerdict {
        val chain = controlChain(brand) { id -> query(CONTROLLERS, listOf(id)) { it.getLong(0) } }
        val companies = labels(chain).let { labels -> chain.map { Company(labels[it] ?: "Q$it", "Q$it") } }
        val byId = chain.zip(companies).toMap()
        val findings = findings(chain)
        val texts = findingTexts(findings.map { it.id })
        return BrandVerdict(
            brand = companies.first(),
            chain = companies,
            criteria =
                criteria.map { c ->
                    val mine = findings.filter { it.criterion == c.id }
                    CriterionResult(
                        id = c.id,
                        name = c.name,
                        light =
                            when (lightOf(mine.map { it.outcome })) {
                                Outcome.NEGATIVE -> Light.RED
                                Outcome.POSITIVE -> Light.GREEN
                                null -> Light.NO_DATA
                            },
                        findings =
                            mine.map { f ->
                                val t = texts[f.id].orEmpty()
                                Finding(
                                    company = byId.getValue(f.entity),
                                    reason = LocalizedText(t.mapValues { it.value.first }),
                                    detail = LocalizedText(t.mapValues { it.value.second }),
                                    sourceUrl = f.source,
                                )
                            },
                        note = c.note,
                    )
                },
            isSample = false,
        )
    }

    private fun loadCriteria(): List<CriterionInfo> {
        val names = mutableMapOf<String, MutableMap<String, String>>()
        val notes = mutableMapOf<String, MutableMap<String, String>>()
        query("SELECT criterion, lang, name, note FROM ${AppDatabase.CRITERION_TEXT}") { row ->
            val id = row.getText(0)
            val lang = row.getText(1)
            names.getOrPut(id) { mutableMapOf() }[lang] = row.getText(2)
            if (!row.isNull(3)) notes.getOrPut(id) { mutableMapOf() }[lang] = row.getText(3)
        }
        return query("SELECT id FROM ${AppDatabase.CRITERION} ORDER BY position") { it.getText(0) }.map { id ->
            CriterionInfo(id, LocalizedText(names[id].orEmpty()), notes[id]?.let(::LocalizedText))
        }
    }

    private fun labels(ids: List<Long>): Map<Long, String> =
        query("SELECT id, label FROM ${AppDatabase.ENTITY} WHERE id IN (${marks(ids)})", ids) {
            it.getLong(0) to it.getText(1)
        }.toMap()

    private fun findings(entities: List<Long>): List<FindingRow> {
        val order = entities.withIndex().associate { it.value to it.index }
        return query(
            "SELECT id, entity, criterion, outcome, source FROM ${AppDatabase.FINDING} " +
                "WHERE entity IN (${marks(entities)}) ORDER BY id",
            entities,
        ) {
            FindingRow(
                id = it.getLong(0),
                entity = it.getLong(1),
                criterion = it.getText(2),
                outcome = if (it.getText(3) == AppDatabase.NEGATIVE) Outcome.NEGATIVE else Outcome.POSITIVE,
                source = it.getText(4),
            )
        }.sortedBy { order.getValue(it.entity) } // nearest company first, as in the chain
    }

    /** finding id -> lang -> (reason, detail). */
    private fun findingTexts(ids: List<Long>): Map<Long, Map<String, Pair<String, String>>> {
        if (ids.isEmpty()) return emptyMap()
        val out = mutableMapOf<Long, MutableMap<String, Pair<String, String>>>()
        query(
            "SELECT finding, lang, reason, detail FROM ${AppDatabase.FINDING_TEXT} WHERE finding IN (${marks(ids)})",
            ids,
        ) { out.getOrPut(it.getLong(0)) { mutableMapOf() }[it.getText(1)] = it.getText(2) to it.getText(3) }
        return out
    }

    private fun <T> query(
        sql: String,
        args: List<Any> = emptyList(),
        map: (SQLiteStatement) -> T,
    ): List<T> =
        db.prepare(sql).use { st ->
            args.forEachIndexed { i, a ->
                when (a) {
                    is Long -> st.bindLong(i + 1, a)
                    else -> st.bindText(i + 1, a.toString())
                }
            }
            buildList { while (st.step()) add(map(st)) }
        }

    override fun close() = db.close()

    private companion object {
        const val CONTROLLERS = "SELECT controller FROM ${AppDatabase.CONTROLLER} WHERE entity = ?"

        fun marks(values: List<*>) = values.joinToString(",") { "?" }
    }
}
