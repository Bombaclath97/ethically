// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.model.BrandVerdict
import io.github.bombaclath97.ethically.shared.model.ProductInfo
import io.github.bombaclath97.ethically.shared.profile.UserProfile
import io.github.bombaclath97.ethically.shared.profile.overallLight
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.back
import io.github.bombaclath97.ethically.shared.resources.brand_inferred
import io.github.bombaclath97.ethically.shared.resources.brand_listed
import io.github.bombaclath97.ethically.shared.resources.brands_on_product
import io.github.bombaclath97.ethically.shared.resources.product_data
import io.github.bombaclath97.ethically.shared.resources.sample_banner
import io.github.bombaclath97.ethically.shared.resources.unknown_brand
import io.github.bombaclath97.ethically.shared.resources.who_behind
import io.github.bombaclath97.ethically.shared.ui.theme.AppIcons
import io.github.bombaclath97.ethically.shared.ui.theme.Ink
import io.github.bombaclath97.ethically.shared.ui.theme.tone
import org.jetbrains.compose.resources.stringResource

private val SectionGap = 24.dp

/**
 * The result for one brand: the overall light for the user's [profile] (the whole screen takes a faint
 * tint of it), who is behind the brand, then each criterion.
 */
@Composable
fun VerdictScreen(
    verdict: BrandVerdict,
    language: String,
    onBack: () -> Unit,
    profile: UserProfile = UserProfile(),
) {
    val overall = overallLight(verdict.criteria, profile)
    Column(
        Modifier
            .fillMaxSize()
            .background(
                overall.light.level
                    .tone()
                    .tint,
            ).safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = SectionGap),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
    ) {
        Header(verdict, onBack)
        ResultHeadline(overall)
        if (verdict.isSample) {
            Block(color = MaterialTheme.colorScheme.primary) {
                Text(stringResource(Res.string.sample_banner), style = MaterialTheme.typography.bodySmall, color = Ink)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Kicker(stringResource(Res.string.who_behind))
            if (verdict.brandKnown) {
                ControlChain(verdict.chain)
            } else {
                Block {
                    Text(
                        stringResource(Res.string.unknown_brand, verdict.brand.name),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        CriteriaSections(overall, language)
    }
}

/** Back, and what the result is about: the product scanned (when there is one) or the brand. */
@Composable
private fun Header(
    verdict: BrandVerdict,
    onBack: () -> Unit,
) {
    val product = verdict.product
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundIconButton(AppIcons.Back, stringResource(Res.string.back), onBack)
            Text(
                product?.name ?: verdict.brand.name,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }
        product?.let { ProductLines(it, verdict.brandKnown) }
    }
}

/** Open Food Facts, Open Beauty Facts, Open Products Facts. */
private val SOURCE_NAMES =
    mapOf(
        "openfoodfacts" to "Open Food Facts",
        "openbeautyfacts" to "Open Beauty Facts",
        "openproductsfacts" to "Open Products Facts",
    )

/** Which of the product's brands the result is about: it can be wrong, so it is shown, with the source. */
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
    Column(Modifier.fillMaxWidth()) {
        if (product.brand.isNotEmpty()) {
            Text(
                stringResource(brandLine, product.brand),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinkButton(
            stringResource(Res.string.product_data, SOURCE_NAMES[product.source] ?: product.source),
            product.url,
        )
    }
}
