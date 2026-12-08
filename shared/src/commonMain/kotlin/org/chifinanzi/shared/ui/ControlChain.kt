package org.chifinanzi.shared.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.model.Company
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.chain_brand
import org.chifinanzi.shared.resources.chain_controlled_by
import org.chifinanzi.shared.resources.chain_owner
import org.chifinanzi.shared.resources.no_controller
import org.jetbrains.compose.resources.stringResource

private val RailWidth = 28.dp
private val RailDot = 6.dp
private val RailDotBrand = 8.dp
private val RailStroke = 2.dp

/** The control chain as a vertical rail: brand at the top, ultimate owner at the bottom. */
@Composable
internal fun ControlChain(chain: List<Company>) {
    if (chain.size <= 1) {
        chain.firstOrNull()?.let { ChainNode(it, isFirst = true, isLast = true, caption = null) }
        Text(
            stringResource(Res.string.no_controller),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column {
        chain.forEachIndexed { i, company ->
            val caption =
                when (i) {
                    0 -> Res.string.chain_brand
                    chain.lastIndex -> Res.string.chain_owner
                    else -> null
                }
            ChainNode(
                company,
                isFirst = i == 0,
                isLast = i == chain.lastIndex,
                caption = caption?.let { stringResource(it) },
            )
        }
    }
}

@Composable
private fun ChainNode(
    company: Company,
    isFirst: Boolean,
    isLast: Boolean,
    caption: String?,
) {
    val ends = isFirst || isLast
    val colors = MaterialTheme.colorScheme
    Row(Modifier.height(IntrinsicSize.Min)) {
        Rail(lineAbove = !isFirst, lineBelow = !isLast, dot = if (ends) RailDotBrand else RailDot)
        Surface(
            shape = MaterialTheme.shapes.small,
            color = if (ends) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (ends) colors.onPrimaryContainer else colors.onSurface,
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                caption?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                Text(company.name, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    if (!isLast) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Rail(lineAbove = true, lineBelow = true, dot = null)
            Text(
                stringResource(Res.string.chain_controlled_by),
                Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A piece of the chain's rail, with a dot at its middle (a company) or without (the link between two). */
@Composable
private fun Rail(
    lineAbove: Boolean,
    lineBelow: Boolean,
    dot: Dp?,
) {
    val rail = MaterialTheme.colorScheme.outline
    val dotColor = MaterialTheme.colorScheme.primary
    Canvas(Modifier.width(RailWidth).fillMaxHeight()) {
        val x = size.width / 2
        val y = size.height / 2
        val stroke = RailStroke.toPx()
        if (lineAbove) drawLine(rail, Offset(x, 0f), Offset(x, y), stroke)
        if (lineBelow) drawLine(rail, Offset(x, y), Offset(x, size.height), stroke)
        dot?.let { drawCircle(dotColor, radius = it.toPx() / 2, center = Offset(x, y)) }
    }
}
