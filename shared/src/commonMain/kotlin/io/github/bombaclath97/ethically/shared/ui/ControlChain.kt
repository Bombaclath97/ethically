// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.model.Company
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.chain_brand
import io.github.bombaclath97.ethically.shared.resources.chain_controlled_by
import io.github.bombaclath97.ethically.shared.resources.chain_owner
import io.github.bombaclath97.ethically.shared.resources.no_controller
import io.github.bombaclath97.ethically.shared.ui.theme.Ink
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import io.github.bombaclath97.ethically.shared.ui.theme.VioletMuted
import org.jetbrains.compose.resources.stringResource

private val LinkHeight = 26.dp
private val RailIndent = 26.dp
private val RailWidth = 2.dp
private const val NODE_ALPHA = 0.07f

/**
 * The control chain, top to bottom: the brand, each company controlling the previous one, and the ultimate
 * owner in lime. Each step says how it is linked to the next.
 */
@Composable
internal fun ControlChain(chain: List<Company>) {
    Column {
        chain.forEachIndexed { i, company ->
            val last = i == chain.lastIndex && chain.size > 1
            val caption =
                when {
                    i == 0 -> stringResource(Res.string.chain_brand)
                    last -> stringResource(Res.string.chain_owner)
                    else -> null
                }
            ChainNode(company, caption, highlighted = last)
            if (i < chain.lastIndex) ChainLink()
        }
        if (chain.size <= 1) {
            Text(
                stringResource(Res.string.no_controller),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChainNode(
    company: Company,
    caption: String?,
    highlighted: Boolean,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (highlighted) Lime else Color.White.copy(alpha = NODE_ALPHA),
        contentColor = if (highlighted) Ink else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(company.name, style = MaterialTheme.typography.titleLarge)
            caption?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlighted) Ink else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The line between two companies, with what links them. */
@Composable
private fun ChainLink() {
    Row(
        Modifier.height(LinkHeight).padding(start = RailIndent),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.width(RailWidth).height(LinkHeight).background(VioletMuted)) {}
        Text(
            stringResource(Res.string.chain_controlled_by),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
