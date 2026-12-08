// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.bombaclath97.ethically.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.bombaclath97.ethically.shared.resources.Res
import io.github.bombaclath97.ethically.shared.resources.back
import io.github.bombaclath97.ethically.shared.ui.theme.AppIcons
import io.github.bombaclath97.ethically.shared.ui.theme.LeafGreen
import io.github.bombaclath97.ethically.shared.ui.theme.Lime
import org.jetbrains.compose.resources.stringResource

/** Side margin of every screen. */
internal val ScreenPadding = 20.dp
internal val BlockPadding = 16.dp
private val RoundButton = 44.dp
private val RoundButtonIcon = 22.dp
private val LinkIcon = 16.dp
private val LinkIconGap = 6.dp

/** A small, widely tracked, upper-case heading above a section ("WHO YOU FUND"). */
@Composable
internal fun Kicker(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text.uppercase(),
        modifier.semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

/**
 * The app name as one word in two greens, "Ethic" + "Ally": read together, "ethically". Read out as
 * "Ethic Ally".
 */
@Composable
internal fun Wordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayLarge,
) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Lime)) { append("Ethic") }
            withStyle(SpanStyle(color = LeafGreen)) { append("Ally") }
        },
        modifier.semantics {
            heading()
            contentDescription = "Ethic Ally"
        },
        style = style,
    )
}

/** A round icon button on a raised disc: the app's back, close, settings and info buttons. */
@Composable
internal fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(RoundButton),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(RoundButtonIcon))
    }
}

/** A screen's top bar: back, then a title. */
@Composable
internal fun BackBar(
    title: String?,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RoundIconButton(AppIcons.Back, stringResource(Res.string.back), onBack)
        title?.let {
            Text(
                it,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.displaySmall,
            )
        } ?: Box(Modifier.weight(1f))
        trailing()
    }
}

/** A rounded, raised block of content (a card without elevation). */
@Composable
internal fun Block(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(color = color, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(BlockPadding), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A link to a web page (a source, a licence): text with an "opens outside" arrow. */
@Composable
internal fun LinkButton(
    text: String,
    url: String,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = { uriHandler.openUri(url) },
        modifier = modifier.semantics { role = Role.Button },
        // Flush with the text above it; the touch target stays 48dp high.
        contentPadding = PaddingValues(end = LinkIconGap),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LinkIconGap)) {
            Text(text)
            Icon(AppIcons.External, contentDescription = null, modifier = Modifier.size(LinkIcon))
        }
    }
}
