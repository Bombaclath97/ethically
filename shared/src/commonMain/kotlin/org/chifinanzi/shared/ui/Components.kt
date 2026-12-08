package org.chifinanzi.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.chifinanzi.shared.resources.Res
import org.chifinanzi.shared.resources.back
import org.chifinanzi.shared.ui.theme.AppIcons
import org.jetbrains.compose.resources.stringResource

/** Side margin of every screen. */
internal val ScreenPadding = 20.dp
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

/** The app name: "Ethic" in serif, "Ally" in bold ink — read together, "ethically". */
@Composable
internal fun Wordmark(modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)) { append("Ethic") }
            withStyle(SpanStyle(fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)) {
                append("Ally")
            }
        },
        modifier.semantics {
            heading()
            contentDescription = "Ethic Ally"
        },
        style = MaterialTheme.typography.titleLarge,
    )
}

/** A screen's top bar: back, then a title. */
@Composable
internal fun BackBar(
    title: String?,
    onBack: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(end = ScreenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onBack) {
            Icon(AppIcons.Back, contentDescription = stringResource(Res.string.back))
        }
        title?.let {
            Text(
                it,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }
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
