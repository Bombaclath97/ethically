// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.core

/**
 * The database the app ships with, written by `importer app-db` and read offline by the app.
 *
 * It is small on purpose: the control decisions (shares, territory, licensees...) and the criteria are
 * already applied by the importer, so the app only stores
 * - who controls whom ([CONTROLLER]: only edges that mean control),
 * - the facts that make a criterion fire on each company ([FINDING]),
 * - and the names to find brands by ([NAME]).
 * The app walks the chain up with [controlChain] and colors each criterion with [lightOf].
 *
 * Texts are per language (`lang` columns, "en" always present). Content: CC BY-SA 4.0, see [META].
 */
object AppDatabase {
    /** Bump on any incompatible change; the app refuses a database with another version. */
    const val SCHEMA_VERSION = 5
    const val FILE_NAME = "ethically.db"

    const val META = "meta"
    const val ENTITY = "entity"
    const val NAME = "name"
    const val CONTROLLER = "controller"
    const val CRITERION = "criterion"
    const val CRITERION_TEXT = "criterion_text"
    const val FINDING = "finding"
    const val FINDING_TEXT = "finding_text"
    const val PRODUCT_RULE = "product_rule"
    const val PRODUCT_RULE_TEXT = "product_rule_text"

    /** Keys of [META]. */
    object Meta {
        const val SCHEMA_VERSION = "schema_version"
        const val BUILT_AT = "built_at"
        const val TERRITORY = "territory"
        const val LICENSE = "license"
        const val SOURCES = "sources"
    }

    // Values of `criterion.scope`: which findings along the control chain count.

    /** The brand and every company controlling it: a fact about a controller applies to its brands. */
    const val SCOPE_GROUP = "group"

    /** The brand alone (e.g. a certification of that brand): facts about its controllers do not count. */
    const val SCOPE_BRAND = "brand"

    /** Only the companies controlling the brand (e.g. a parent company's policy), not the brand itself. */
    const val SCOPE_OWNERS = "owners"

    /** The scanned product itself, judged by the app with the product rules. */
    const val SCOPE_PRODUCT = "product"

    /** Values of `finding.outcome` and `product_rule.outcome`. */
    const val NEGATIVE = "negative"
    const val POSITIVE = "positive"

    val CREATE: List<String> =
        listOf(
            "CREATE TABLE $META (key TEXT PRIMARY KEY, value TEXT NOT NULL)",
            // Wikidata items: brands and companies. id is the numeric QID.
            "CREATE TABLE $ENTITY (id INTEGER PRIMARY KEY, label TEXT NOT NULL)",
            // Labels and aliases in normalizeName() form; rank 0 is the best match for that name.
            "CREATE TABLE $NAME (norm TEXT NOT NULL, entity INTEGER NOT NULL, rank INTEGER NOT NULL, " +
                "PRIMARY KEY (norm, entity)) WITHOUT ROWID",
            "CREATE TABLE $CONTROLLER (entity INTEGER NOT NULL, controller INTEGER NOT NULL, " +
                "PRIMARY KEY (entity, controller)) WITHOUT ROWID",
            // position: display order; scope: SCOPE_GROUP, SCOPE_BRAND, SCOPE_OWNERS (findings below) or
            // SCOPE_PRODUCT (product rules); databases: for product criteria, the Open *Facts databases whose
            // products they apply to (space-separated, e.g. "openbeautyfacts"), NULL for all.
            // opt_in: 1 when the criterion is off until the user turns it on.
            "CREATE TABLE $CRITERION (id TEXT PRIMARY KEY, position INTEGER NOT NULL, scope TEXT NOT NULL, " +
                "databases TEXT, opt_in INTEGER NOT NULL)",
            // checked: the sources looked at, shown when nothing is found; description: what the criterion
            // means, shown where the user chooses the criteria that matter to them.
            "CREATE TABLE $CRITERION_TEXT (criterion TEXT NOT NULL, lang TEXT NOT NULL, name TEXT NOT NULL, " +
                "note TEXT, checked TEXT, description TEXT NOT NULL, PRIMARY KEY (criterion, lang)) WITHOUT ROWID",
            "CREATE TABLE $FINDING (id INTEGER PRIMARY KEY, entity INTEGER NOT NULL, criterion TEXT NOT NULL, " +
                "outcome TEXT NOT NULL, source TEXT NOT NULL)",
            "CREATE INDEX finding_entity ON $FINDING(entity)",
            // reason: the rule that fired ("arms or defence industry"); detail: the fact ("firearms industry").
            "CREATE TABLE $FINDING_TEXT (finding INTEGER NOT NULL, lang TEXT NOT NULL, reason TEXT NOT NULL, " +
                "detail TEXT NOT NULL, PRIMARY KEY (finding, lang)) WITHOUT ROWID",
            // Judged by the app on the scanned product: field (Open Food Facts) has one of the values
            // (space-separated).
            "CREATE TABLE $PRODUCT_RULE (id INTEGER PRIMARY KEY, criterion TEXT NOT NULL, field TEXT NOT NULL, " +
                "vals TEXT NOT NULL, outcome TEXT NOT NULL)",
            "CREATE TABLE $PRODUCT_RULE_TEXT (rule INTEGER NOT NULL, lang TEXT NOT NULL, reason TEXT NOT NULL, " +
                "PRIMARY KEY (rule, lang)) WITHOUT ROWID",
        )
}

/** How far up a control chain is followed (the importer's resolver uses the same limit). */
const val MAX_CHAIN_DEPTH = 6

/**
 * The brand [start] and every company controlling it, nearest first, breadth-first: a brand can have
 * more than one controller (e.g. a joint venture). Cycles in the data are tolerated.
 */
fun controlChain(
    start: Long,
    maxDepth: Int = MAX_CHAIN_DEPTH,
    controllersOf: (Long) -> List<Long>,
): List<Long> {
    val depthOf = linkedMapOf(start to 0)
    val queue = ArrayDeque(listOf(start))
    while (queue.isNotEmpty()) {
        val node = queue.removeFirst()
        val depth = depthOf.getValue(node)
        if (depth >= maxDepth) continue
        for (c in controllersOf(node)) {
            if (c !in depthOf) {
                depthOf[c] = depth + 1
                queue += c
            }
        }
    }
    return depthOf.keys.toList()
}

enum class Outcome { NEGATIVE, POSITIVE }

/**
 * The companies of [chain] (the brand first) whose findings count for a criterion with [scope]
 * (one of the `AppDatabase.SCOPE_*` values).
 */
fun <T> chainFor(
    scope: String,
    chain: List<T>,
): List<T> =
    when (scope) {
        AppDatabase.SCOPE_BRAND -> chain.take(1)
        AppDatabase.SCOPE_OWNERS -> chain.drop(1)
        AppDatabase.SCOPE_PRODUCT -> emptyList()
        else -> chain
    }

/** A criterion is negative if any company in the chain has a negative finding, else positive if any has one. */
fun lightOf(outcomes: Collection<Outcome>): Outcome? =
    when {
        Outcome.NEGATIVE in outcomes -> Outcome.NEGATIVE
        Outcome.POSITIVE in outcomes -> Outcome.POSITIVE
        else -> null
    }
