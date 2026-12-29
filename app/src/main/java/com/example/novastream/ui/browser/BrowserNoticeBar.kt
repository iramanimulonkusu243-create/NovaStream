package com.example.novastream.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.util.HttpIssue
import com.example.novastream.util.classifyHttpStatus

private class NoticeAction(val label: String, val onClick: () -> Unit)

/**
 * Bandeau d'information posé au-dessus de la page : il explique ce qui se passe (erreur du site, connexion Google refusée,
 * moteur Web ancien) et propose une action, mais ne cache jamais la page. Il se ferme d'un appui sur la croix.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BrowserNoticeBar(
    notice: BrowserNotice,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    /** Adresse à ouvrir dans le navigateur du téléphone ; null = la page affichée. */
    onOpenInBrowser: (String?) -> Unit,
    onClearSiteData: () -> Unit,
    onUpdateEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val retry = NoticeAction(stringResource(R.string.action_retry), onRetry)
    val openCurrent = NoticeAction(stringResource(R.string.browser_notice_action_open_browser)) { onOpenInBrowser(null) }
    val title: String
    val message: String
    val actions: List<NoticeAction>
    when (notice) {
        is BrowserNotice.Http -> {
            val issue = classifyHttpStatus(notice.code)
            title = stringResource(R.string.browser_notice_http_title, notice.code)
            message = stringResource(
                when (issue) {
                    HttpIssue.BAD_REQUEST -> R.string.browser_notice_http_bad_request
                    HttpIssue.DENIED -> R.string.browser_notice_http_denied
                    HttpIssue.TOO_MANY_REQUESTS -> R.string.browser_notice_http_too_many
                    HttpIssue.SERVER -> R.string.browser_notice_http_server
                    HttpIssue.OTHER, null -> R.string.browser_notice_http_other
                }
            )
            actions = when (issue) {
                HttpIssue.BAD_REQUEST -> listOf(
                    NoticeAction(stringResource(R.string.browser_notice_action_clear_site), onClearSiteData),
                    retry,
                    openCurrent
                )
                HttpIssue.DENIED, HttpIssue.SERVER -> listOf(openCurrent, retry)
                else -> listOf(retry)
            }
        }
        is BrowserNotice.GoogleSignIn -> {
            title = stringResource(R.string.browser_notice_google_title)
            message = stringResource(R.string.browser_notice_google_message)
            actions = listOf(
                NoticeAction(stringResource(R.string.browser_notice_action_open_browser)) { onOpenInBrowser(notice.siteUrl) }
            )
        }
        is BrowserNotice.OldEngine -> {
            title = stringResource(R.string.browser_notice_engine_title)
            message = stringResource(R.string.browser_notice_engine_message, notice.major)
            actions = listOf(NoticeAction(stringResource(R.string.browser_notice_action_update), onUpdateEngine))
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = 4.dp
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.padding(top = 2.dp).size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(top = 2.dp)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(message, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.browser_notice_dismiss))
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                actions.forEach { action -> TextButton(onClick = action.onClick) { Text(action.label) } }
            }
        }
    }
}
