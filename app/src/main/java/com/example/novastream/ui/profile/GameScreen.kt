package com.example.novastream.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.util.GUESS_MAX
import com.example.novastream.util.GuessResult
import com.example.novastream.util.evaluateGuess
import com.example.novastream.util.newSecret

/** Mini-jeu : deviner un nombre entre 1 et GUESS_MAX. Seules les propositions valides comptent comme essais. */
@Composable
fun GameScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // rememberSaveable : le nombre secret ne change pas quand on tourne l'écran.
    var secret by rememberSaveable { mutableStateOf(newSecret()) }
    var attempts by rememberSaveable { mutableStateOf(0) }
    var input by rememberSaveable { mutableStateOf("") }
    var result by rememberSaveable { mutableStateOf<GuessResult?>(null) }

    val won = result == GuessResult.CORRECT

    fun submit() {
        val outcome = evaluateGuess(secret, input.trim().toIntOrNull())
        result = outcome
        if (outcome != GuessResult.INVALID) {
            attempts += 1
            input = ""
        }
    }

    fun restart() {
        secret = newSecret()
        attempts = 0
        input = ""
        result = null
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.game_title), onBack = onBack)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.game_intro, GUESS_MAX),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter { char -> char.isDigit() }.take(3) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !won,
                singleLine = true,
                label = { Text(stringResource(R.string.game_input_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (input.isNotBlank()) submit() })
            )
            if (won) {
                Button(onClick = { restart() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.game_replay))
                }
            } else {
                Button(onClick = { submit() }, enabled = input.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.game_guess))
                }
            }

            val message: String? = when (result) {
                null -> null
                GuessResult.INVALID -> stringResource(R.string.game_invalid, GUESS_MAX)
                GuessResult.TOO_LOW -> stringResource(R.string.game_too_low)
                GuessResult.TOO_HIGH -> stringResource(R.string.game_too_high)
                GuessResult.CORRECT -> context.resources.getQuantityString(R.plurals.game_won, attempts, attempts)
            }
            if (message != null) {
                Text(
                    message,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (won) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                )
            }
            if (attempts > 0 && !won) {
                Text(
                    stringResource(R.string.game_attempts, attempts),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
