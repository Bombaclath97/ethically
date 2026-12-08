// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import io.github.bombaclath97.ethically.core.AppDatabase
import io.github.bombaclath97.ethically.core.Outcome
import io.github.bombaclath97.ethically.core.chainFor
import io.github.bombaclath97.ethically.core.controlChain
import io.github.bombaclath97.ethically.core.lightOf
import io.github.bombaclath97.ethically.core.normalizeName
import io.github.bombaclath97.ethically.core.products.Product
import io.github.bombaclath97.ethically.core.products.ProductRule
import io.github.bombaclath97.ethically.core.products.displayValue
import io.github.bombaclath97.ethically.core.products.matchProductRules
import io.github.bombaclath97.ethically.shared.model.BrandVerdict
import io.github.bombaclath97.ethically.shared.model.Company
import io.github.bombaclath97.ethically.shared.model.CriterionInfo
import io.github.bombaclath97.ethically.shared.model.CriterionResult
import io.github.bombaclath97.ethically.shared.model.Finding
import io.github.bombaclath97.ethically.shared.model.Light
import io.github.bombaclath97.ethically.shared.model.LocalizedText
import io.github.bombaclath97.ethically.shared.model.Scope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** Thrown when the database was built for another version of the app. */
class IncompatibleDatabaseException(
    found: String?,
) : IllegalStateException("Database schema $found, the app reads ${AppDatabase.SCHEMA_VERSION}")

@Suppress("LongParameterList") // a database row
private class CriterionRow(
    val id: String,
    /** One of the `AppDatabase.SCOPE_*` values: which companies of the chain count. */
    val dbScope: String,
    /** The Open *Facts databases of scanned products it is shown for; null for all. */
    val databases: Set<String>?,
    val optIn: Boolean,
    val name: LocalizedText,
    val note: LocalizedText?,
    val checked: LocalizedText?,
    val description: LocalizedText?,
) {
    /** How the app shows it: about the product, or about the brand and its group. */
    val scope: Scope get() = if (dbScope == AppDatabase.SCOPE_PRODUCT) Scope.PRODUCT else Scope.GROUP
}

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

    private val criteria: List<CriterionRow> = loadCriteria()

    override suspend fun criteria(): List<CriterionInfo> =
        criteria.map {
            CriterionInfo(id = it.id, name = it.name, scope = it.scope, description = it.description, optIn = it.optIn)
        }

    private val productRules: List<ProductRule> = loadProductRules()

    /** rule id -> its reason. */
    private val productReasons: Map<Long, LocalizedText> = loadProductReasons()

    override val productFields: Set<String> = productRules.map { it.field }.toSet()

    override suspend fun productCriteria(product: Product): List<CriterionResult> {
        val subject = Company(product.name ?: product.barcode, "")
        val applicable =
            criteria.filter { c ->
                c.scope == Scope.PRODUCT &&
                    c.databases?.contains(product.source) != false
            }
        return applicable.map { c ->
            val rules = productRules.filter { it.criterion == c.id }
            val matches = matchProductRules(rules, product)
            val looked = rules.any { product.facts[it.field].orEmpty().isNotEmpty() }
            CriterionResult(
                id = c.id,
                name = c.name,
                light = light(matches.map { it.rule.outcome }),
                findings =
                    matches.map { m ->
                        Finding(
                            company = subject,
                            reason = productReasons.getValue(m.rule.id),
                            // Which value matched, when a rule has several (a grade, one of many labels).
                            detail = LocalizedText.of(if (m.rule.values.size > 1) displayValue(m.value) else ""),
                            sourceUrl = product.url,
                        )
                    },
                note = c.note,
                scope = Scope.PRODUCT,
                // No value for these fields on the product: nothing was looked at, so "no data".
                checked = c.checked?.takeIf { looked },
                optIn = c.optIn,
                databases = c.databases,
            )
        }
    }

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
                criteria.filter { it.scope == Scope.GROUP }.map { c ->
                    val judged = chainFor(c.dbScope, chain).toSet()
                    val mine = findings.filter { it.criterion == c.id && it.entity in judged }
                    CriterionResult(
                        id = c.id,
                        name = c.name,
                        light = light(mine.map { it.outcome }),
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
                        // E.g. a criterion on the owners of a brand nobody controls: nothing to look at.
                        checked = c.checked?.takeIf { judged.isNotEmpty() },
                        optIn = c.optIn,
                        databases = c.databases,
                    )
                },
            isSample = false,
        )
    }

    private fun loadCriteria(): List<CriterionRow> {
        val names = mutableMapOf<String, MutableMap<String, String>>()
        val notes = mutableMapOf<String, MutableMap<String, String>>()
        val checked = mutableMapOf<String, MutableMap<String, String>>()
        val descriptions = mutableMapOf<String, MutableMap<String, String>>()
        query("SELECT criterion, lang, name, note, checked, description FROM ${AppDatabase.CRITERION_TEXT}") { row ->
            val id = row.getText(0)
            val lang = row.getText(1)
            names.getOrPut(id) { mutableMapOf() }[lang] = row.getText(2)
            if (!row.isNull(3)) notes.getOrPut(id) { mutableMapOf() }[lang] = row.getText(3)
            if (!row.isNull(4)) checked.getOrPut(id) { mutableMapOf() }[lang] = row.getText(4)
            descriptions.getOrPut(id) { mutableMapOf() }[lang] = row.getText(5)
        }
        val optIn = mutableSetOf<String>()
        return query("SELECT id, scope, databases, opt_in FROM ${AppDatabase.CRITERION} ORDER BY position") {
            if (it.getLong(3) == 1L) optIn += it.getText(0)
            Triple(it.getText(0), it.getText(1), if (it.isNull(2)) null else it.getText(2))
        }.map { (id, scope, databases) ->
            CriterionRow(
                id = id,
                dbScope = scope,
                databases = databases?.split(' ')?.toSet(),
                optIn = id in optIn,
                name = LocalizedText(names[id].orEmpty()),
                note = notes[id]?.let(::LocalizedText),
                checked = checked[id]?.let(::LocalizedText),
                description = descriptions[id]?.let(::LocalizedText),
            )
        }
    }

    private fun loadProductRules(): List<ProductRule> =
        query("SELECT id, criterion, field, vals, outcome FROM ${AppDatabase.PRODUCT_RULE} ORDER BY id") {
            ProductRule(
                id = it.getLong(0),
                criterion = it.getText(1),
                field = it.getText(2),
                values = it.getText(3).split(' ').toSet(),
                outcome = if (it.getText(4) == AppDatabase.NEGATIVE) Outcome.NEGATIVE else Outcome.POSITIVE,
            )
        }

    private fun loadProductReasons(): Map<Long, LocalizedText> {
        val texts = mutableMapOf<Long, MutableMap<String, String>>()
        query("SELECT rule, lang, reason FROM ${AppDatabase.PRODUCT_RULE_TEXT}") {
            texts.getOrPut(it.getLong(0)) { mutableMapOf() }[it.getText(1)] = it.getText(2)
        }
        return texts.mapValues { LocalizedText(it.value) }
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

    private fun light(outcomes: List<Outcome>): Light =
        when (lightOf(outcomes)) {
            Outcome.NEGATIVE -> Light.RED
            Outcome.POSITIVE -> Light.GREEN
            null -> Light.NO_DATA
        }

    private companion object {
        const val CONTROLLERS = "SELECT controller FROM ${AppDatabase.CONTROLLER} WHERE entity = ?"

        fun marks(values: List<*>) = values.joinToString(",") { "?" }
    }
}
