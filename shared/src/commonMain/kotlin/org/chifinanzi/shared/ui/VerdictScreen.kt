package org.chifinanzi.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.model.BrandVerdict
import org.chifinanzi.shared.model.CriterionResult
import org.chifinanzi.shared.model.Finding
import org.chifinanzi.shared.model.Light
import org.chifinanzi.shared.model.ProductInfo
import org.chifinanzi.shared.model.Scope
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.back
import org.chifinanzi.shared.resources.brand_inferred
import org.chifinanzi.shared.resources.brand_listed
import org.chifinanzi.shared.resources.brands_on_product
import org.chifinanzi.shared.resources.checked_label
import org.chifinanzi.shared.resources.controlled_by
import org.chifinanzi.shared.resources.light_green
import org.chifinanzi.shared.resources.light_no_data
import org.chifinanzi.shared.resources.light_none_found
import org.chifinanzi.shared.resources.light_red
import org.chifinanzi.shared.resources.no_controller
import org.chifinanzi.shared.resources.product
import org.chifinanzi.shared.resources.product_data
import org.chifinanzi.shared.resources.sample_banner
import org.chifinanzi.shared.resources.section_group
import org.chifinanzi.shared.resources.section_product
import org.chifinanzi.shared.resources.source
import org.chifinanzi.shared.resources.unknown_brand
import org.chifinanzi.shared.resources.why
import org.jetbrains.compose.resources.stringResource

private val Red = Color(0xFFC62828)
private val Green = Color(0xFF2E7D32)
private val Grey = Color(0xFF9E9E9E)

/** The verdict for one brand: who controls it, then one traffic light per criterion with the why. */
@Composable
fun VerdictScreen(
    verdict: BrandVerdict,
    language: String,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) { Text("← " + stringResource(Res.string.back)) }
        Text(verdict.brand.name, style = MaterialTheme.typography.headlineMedium)
        if (verdict.isSample) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Text(
                    stringResource(Res.string.sample_banner),
                    Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        verdict.product?.let { ProductCard(it, verdict.brandKnown) }
        if (verdict.brandKnown) {
            Text(stringResource(Res.string.controlled_by), style = MaterialTheme.typography.titleSmall)
            val chain = verdict.chain.drop(1)
            Text(
                if (chain.isEmpty()) {
                    stringResource(
                        Res.string.no_controller,
                    )
                } else {
                    verdict.chain.joinToString(" → ") { it.name }
                },
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Text(
                stringResource(Res.string.unknown_brand, verdict.brand.name),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        HorizontalDivider()
        for ((scope, title) in listOf(
            Scope.PRODUCT to Res.string.section_product,
            Scope.GROUP to Res.string.section_group,
        )) {
            val results = verdict.criteria.filter { it.scope == scope }
            if (results.isEmpty()) continue
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            results.sortedBy { it.light.ordinal }.forEach { CriterionCard(it, language) }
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

/** Which product was scanned and which of its brands the verdict is about: it can be wrong, so it is shown. */
@Composable
private fun ProductCard(
    product: ProductInfo,
    brandKnown: Boolean,
) {
    val uriHandler = LocalUriHandler.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.product), style = MaterialTheme.typography.labelLarge)
            product.name?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            val brandLine =
                when {
                    !brandKnown -> Res.string.brands_on_product
                    product.brandInferred -> Res.string.brand_inferred
                    else -> Res.string.brand_listed
                }
            if (product.brand.isNotEmpty()) {
                Text(stringResource(brandLine, product.brand), style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = { uriHandler.openUri(product.url) }) {
                Text(stringResource(Res.string.product_data, SOURCE_NAMES[product.source] ?: product.source) + " ↗")
            }
        }
    }
}

@Composable
private fun CriterionCard(
    result: CriterionResult,
    language: String,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LightDot(result.light)
                Column {
                    Text(result.name.get(language), style = MaterialTheme.typography.titleMedium)
                    // Never color alone: the state is always written out too.
                    Text(lightLabel(result), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (result.findings.isNotEmpty()) {
                Text(stringResource(Res.string.why), style = MaterialTheme.typography.labelLarge)
                result.findings.forEach { FindingRow(it, language) }
                result.note?.let { Text(it.get(language), style = MaterialTheme.typography.bodySmall) }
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
    }
}

@Composable
private fun FindingRow(
    finding: Finding,
    language: String,
) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("${finding.company.name}: ${finding.reason.get(language)}", style = MaterialTheme.typography.bodyMedium)
        finding.detail.get(language).takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(
            onClick = { uriHandler.openUri(finding.sourceUrl) },
        ) { Text(stringResource(Res.string.source) + " ↗") }
    }
}

@Composable
private fun LightDot(light: Light) {
    val color =
        when (light) {
            Light.RED -> Red
            Light.GREEN -> Green
            Light.NO_DATA -> Grey
        }
    Box(Modifier.size(20.dp).background(color, CircleShape))
}

@Composable
private fun lightLabel(result: CriterionResult): String =
    when (result.light) {
        Light.RED -> stringResource(Res.string.light_red)
        Light.GREEN -> stringResource(Res.string.light_green)
        // Sources were looked at and said nothing: that is not "no data".
        Light.NO_DATA ->
            stringResource(if (result.checked != null) Res.string.light_none_found else Res.string.light_no_data)
    }
