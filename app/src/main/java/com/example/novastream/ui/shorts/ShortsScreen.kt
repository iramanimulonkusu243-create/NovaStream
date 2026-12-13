package com.example.novastream.ui.shorts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.novastream.R
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ScreenHeader

/**
 * Les Shorts sont regardés dans l'application YouTube : les règles de l'API YouTube interdisent de
 * les relire dans une autre application. Cet onglet n'est donc qu'un raccourci.
 */
@Composable
fun ShortsScreen(
    onOpenShorts: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.shorts_title))
        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Outlined.SmartDisplay,
                title = stringResource(R.string.shorts_headline),
                message = stringResource(R.string.shorts_message)
            ) {
                Button(onClick = onOpenShorts) { Text(stringResource(R.string.shorts_open)) }
            }
        }
    }
}
