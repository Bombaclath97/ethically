package org.chifinanzi.shared.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.model.CriterionResult
import org.chifinanzi.shared.model.Finding
import org.chifinanzi.shared.model.Light
import org.chifinanzi.shared.model.ProductInfo
import org.chifinanzi.shared.model.Scope
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.brand_inferred
import org.chifinanzi.shared.resources.brand_listed
import org.chifinanzi.shared.resources.brands_on_product
import org.chifinanzi.shared.resources.chain_brand
import org.chifinanzi.shared.resources.checked_label
import org.chifinanzi.shared.resources.controlled_by
import org.chifinanzi.shared.resources.light_green
import org.chifinanzi.shared.resources.light_no_data
import org.chifinanzi.shared.resources.light_none_found
import org.chifinanzi.shared.resources.light_red
import org.chifinanzi.shared.resources.product
import org.chifinanzi.shared.resources.product_data
import org.chifinanzi.shared.resources.sample_banner
import org.chifinanzi.shared.resources.section_group
import org.chifinanzi.shared.resources.section_product
import org.chifinanzi.shared.resources.source
import org.chifinanzi.shared.resources.unknown_brand
import org.chifinanzi.shared.resources.why
import org.chifinanzi.shared.ui.theme.LightBadge
import org.chifinanzi.shared.ui.theme.LightLevel
import org.chifinanzi.shared.ui.theme.tone
import org.jetbrains.compose.resources.stringResource

private val Gap = 16.dp
private val SectionGap = 28.dp
private val CardPadding = 16.dp
private val AccentWidth = 5.dp
private val BadgeSize = 34.dp

/**
 * The verdict for one brand: what was scanned, who controls it, then one traffic light per criterion with the
 * why. [summary] is drawn right under the header, above everything else (e.g. one overall light).
 */
@Composable
fun VerdictScreen(
    verdict: BrandVerdict,
    language: String,
    onBack: () -> Unit,
    summary: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        BackBar(title = null, onBack = onBack)
        Column(
            Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = SectionGap),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Header(verdict)
            if (verdict.isSample) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        stringResource(Res.string.sample_banner),
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            summary()
            if (verdict.brandKnown) {
                Kicker(stringResource(Res.string.controlled_by), Modifier.padding(top = SectionGap / 2))
                ControlChain(verdict.chain)
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        stringResource(Res.string.unknown_brand, verdict.brand.name),
                        Modifier.padding(CardPadding),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            for ((scope, title) in listOf(
                Scope.PRODUCT to Res.string.section_product,
                Scope.GROUP to Res.string.section_group,
            )) {
                val results = verdict.criteria.filter { it.scope == scope }
                if (results.isEmpty()) continue
                Spacer(Modifier.height(Gap / 2))
                Kicker(stringResource(title), Modifier.padding(top = Gap))
                results.sortedBy { it.light.ordinal }.forEach { CriterionCard(it, language) }
            }
        }
    }
}

/** What the verdict is about: the product scanned (when there is one) and its brand. */
@Composable
private fun Header(verdict: BrandVerdict) {
    val product = verdict.product
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (product != null) {
            Kicker(stringResource(Res.string.product))
            Text(
                product.name ?: verdict.brand.name,
                style = MaterialTheme.typography.headlineLarge,
            )
            ProductLines(product, verdict.brandKnown)
        } else {
            Kicker(stringResource(Res.string.chain_brand))
            Text(verdict.brand.name, style = MaterialTheme.typography.displaySmall)
        }
    }
}

/** Open Food Facts, Open Beauty Facts, Open Products Facts. */
private val SOURCE_NAMES =
    mapOf(
        "openfoodfacts" to "Open Food Facts",
        "openbeautyfacts" to "Open Beauty Facts",
        "openproductsfacts" to "Open Products Facts",
    )

/** Which of the product's brands the verdict is about: it can be wrong, so it is shown, with the source. */
@Composable
private fun ProductLines(
    product: ProductInfo,
    brandKnown: Boolean,
) {
    val brandLine =
        when {
            !brandKnown -> Res.string.brands_on_product
            product.brandInferred -> Res.string.brand_inferred
            else -> Res.string.brand_listed
        }
    if (product.brand.isNotEmpty()) {
        Text(
            stringResource(brandLine, product.brand),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    LinkButton(
        stringResource(Res.string.product_data, SOURCE_NAMES[product.source] ?: product.source),
        product.url,
    )
}

/** The traffic light of a criterion: "nothing found" (sources looked at) is not "no data". */
private fun CriterionResult.level(): LightLevel =
    when (light) {
        Light.RED -> LightLevel.CONCERN
        Light.GREEN -> LightLevel.POSITIVE
        Light.NO_DATA -> if (checked != null) LightLevel.NOTHING_FOUND else LightLevel.NO_DATA
    }

@Composable
private fun CriterionCard(
    result: CriterionResult,
    language: String,
) {
    val level = result.level()
    val tone = level.tone()
    // Grey states are quieter: no colored edge, the text label in the neutral color.
    val neutral = level == LightLevel.NO_DATA || level == LightLevel.NOTHING_FOUND
    val border = if (level == LightLevel.CONCERN) tone.strong else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            // A colored edge for the eye; the badge shape and the label say the same for everyone else.
            if (!neutral) Box(Modifier.width(AccentWidth).fillMaxHeight().background(tone.strong))
            Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LightBadge(level, size = BadgeSize)
                    Column(Modifier.weight(1f)) {
                        Text(result.name.get(language), style = MaterialTheme.typography.titleMedium)
                        // Never color alone: the state is always written out too.
                        Text(
                            lightLabel(level),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (neutral) MaterialTheme.colorScheme.onSurfaceVariant else tone.strong,
                        )
                    }
                }
                CriterionBody(result, language)
            }
        }
    }
}

@Composable
private fun CriterionBody(
    result: CriterionResult,
    language: String,
) {
    if (result.findings.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(Res.string.why),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        result.findings.forEach { FindingRow(it, language) }
        result.note?.let {
            Text(
                it.get(language),
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        result.checked?.let {
            Text(
                stringResource(Res.string.checked_label, it.get(language)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FindingRow(
    finding: Finding,
    language: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(finding.company.name, style = MaterialTheme.typography.titleSmall)
        Text(finding.reason.get(language), style = MaterialTheme.typography.bodyMedium)
        finding.detail.get(language).takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinkButton(stringResource(Res.string.source), finding.sourceUrl)
    }
}

@Composable
private fun lightLabel(level: LightLevel): String =
    stringResource(
        when (level) {
            LightLevel.CONCERN -> Res.string.light_red
            LightLevel.POSITIVE -> Res.string.light_green
            LightLevel.NOTHING_FOUND -> Res.string.light_none_found
            // CAUTION is not a per-criterion state.
            LightLevel.NO_DATA, LightLevel.CAUTION -> Res.string.light_no_data
        },
    )
