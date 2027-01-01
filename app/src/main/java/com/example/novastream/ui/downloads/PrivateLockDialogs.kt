package com.example.novastream.ui.downloads

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.download.PrivateLockType
import com.example.novastream.download.isValidPrivatePassword
import com.example.novastream.download.isValidPrivatePattern
import com.example.novastream.download.isValidPrivatePin

/**
 * Les écrans du verrou choisi dans l'application pour l'espace privé : choix du type, création (code PIN, schéma ou mot
 * de passe) et déverrouillage. Le secret ne quitte jamais ces écrans : l'écran appelant ne reçoit que la valeur à
 * vérifier ou à enregistrer, et PrivateStore ne garde que son empreinte avec sel.
 */

/** Le déverrouillage par le verrou choisi : saisie du code ou du mot de passe, ou tracé du schéma. */
@Composable
fun PrivateUnlockDialog(
    type: PrivateLockType,
    check: (String) -> Boolean,
    checkPattern: (List<Int>) -> Boolean,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    if (type == PrivateLockType.PATTERN) {
        var errorTick by remember { mutableIntStateOf(0) }
        var attempted by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.files_private_unlock_pattern_title)) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrivatePatternGrid(
                        submitOnEnd = true,
                        errorTick = errorTick,
                        onCellsChange = {},
                        onComplete = { cells ->
                            attempted = true
                            if (checkPattern(cells)) onUnlocked() else errorTick++
                        },
                        modifier = Modifier.size(240.dp)
                    )
                    if (attempted) {
                        Text(
                            stringResource(R.string.files_private_pattern_wrong),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
        )
    } else {
        var value by remember { mutableStateOf("") }
        var error by remember { mutableStateOf(false) }
        val isPin = type == PrivateLockType.PIN
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.files_private_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = value,
                        onValueChange = {
                            value = it
                            error = false
                        },
                        singleLine = true,
                        label = {
                            Text(stringResource(if (isPin) R.string.files_private_lock_pin else R.string.files_private_lock_password))
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        isError = error
                    )
                    if (error) {
                        Text(
                            stringResource(R.string.files_private_lock_wrong),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { if (check(value.trim())) onUnlocked() else error = true },
                    enabled = value.isNotBlank()
                ) { Text(stringResource(R.string.files_private_unlock)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

/** Le choix du type de verrou : celui du téléphone, ou un code PIN, un schéma ou un mot de passe de l'application. */
@Composable
fun PrivateLockChoiceDialog(
    current: PrivateLockType,
    onPick: (PrivateLockType) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.files_private_lock_choose_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (type in PrivateLockType.entries) {
                    val label = stringResource(
                        when (type) {
                            PrivateLockType.DEVICE -> R.string.files_private_lock_device
                            PrivateLockType.PIN -> R.string.files_private_lock_pin
                            PrivateLockType.PATTERN -> R.string.files_private_lock_pattern
                            PrivateLockType.PASSWORD -> R.string.files_private_lock_password
                        }
                    )
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .selectable(selected = type == current, onClick = { onPick(type) })
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = type == current, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

/** La création d'un code PIN ou d'un mot de passe : saisie puis confirmation, avec les messages d'erreur. */
@Composable
fun PrivateSecretSetupDialog(type: PrivateLockType, onSet: (String) -> Unit, onDismiss: () -> Unit) {
    val isPin = type == PrivateLockType.PIN
    var value by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val maxLength = if (isPin) 32 else 64
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (isPin) R.string.files_private_lock_set_pin_title else R.string.files_private_lock_set_password_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val keyboard = KeyboardOptions(
                    keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = if (isPin) it.filter { c -> c in '0'..'9' }.take(maxLength) else it.take(maxLength) },
                    singleLine = true,
                    label = {
                        Text(stringResource(if (isPin) R.string.files_private_lock_pin else R.string.files_private_lock_password))
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = keyboard
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = if (isPin) it.filter { c -> c in '0'..'9' }.take(maxLength) else it.take(maxLength) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.files_private_lock_confirm_hint)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = keyboard
                )
                val problem = when {
                    value.length < 4 -> if (isPin) R.string.files_private_pin_too_short else R.string.files_private_password_too_short
                    value != confirm -> R.string.files_private_lock_mismatch
                    else -> null
                }
                if (problem != null) {
                    Text(
                        stringResource(problem),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSet(value) },
                enabled = value.length >= 4 && value == confirm
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

/** La création d'un schéma : tracé puis confirmation du même tracé, avec les messages d'erreur. */
@Composable
fun PrivatePatternSetupDialog(onSet: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    var first by remember { mutableStateOf<List<Int>?>(null) }
    var current by remember { mutableStateOf(emptyList<Int>()) }
    var errorTick by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (first == null) R.string.files_private_pattern_setup_title else R.string.files_private_pattern_confirm_title
                )
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrivatePatternGrid(
                    submitOnEnd = false,
                    errorTick = errorTick,
                    onCellsChange = { cells ->
                        current = cells
                        if (cells.isNotEmpty()) wrong = false
                    },
                    onComplete = {},
                    modifier = Modifier.size(240.dp)
                )
                val problem = when {
                    wrong -> R.string.files_private_pattern_wrong
                    current.isNotEmpty() && !isValidPrivatePattern(current) -> R.string.files_private_pattern_too_short
                    else -> null
                }
                if (problem != null) {
                    Text(
                        stringResource(problem),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val expected = first
                    if (expected == null) {
                        first = current
                        current = emptyList()
                        errorTick++
                    } else if (expected == current) {
                        onSet(current)
                    } else {
                        first = null
                        current = emptyList()
                        errorTick++
                        wrong = true
                    }
                },
                enabled = isValidPrivatePattern(current)
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

/** La grille 3 × 3 du schéma : on trace d'un doigt, les points suivis s'allument et se relient. */
@Composable
private fun PrivatePatternGrid(
    submitOnEnd: Boolean,
    errorTick: Int,
    onCellsChange: (List<Int>) -> Unit,
    onComplete: (List<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestChange by rememberUpdatedState(onCellsChange)
    val latestComplete by rememberUpdatedState(onComplete)
    var cells by remember { mutableStateOf(emptyList<Int>()) }
    var gridSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(errorTick) {
        if (errorTick > 0) {
            cells = emptyList()
            latestChange(cells)
        }
    }
    val dotColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    fun cellAt(position: Offset): Int? {
        if (gridSize.width <= 0 || gridSize.height <= 0) return null
        if (position.x < 0f || position.y < 0f) return null
        if (position.x >= gridSize.width || position.y >= gridSize.height) return null
        val col = (position.x / (gridSize.width / 3f)).toInt().coerceIn(0, 2)
        val row = (position.y / (gridSize.height / 3f)).toInt().coerceIn(0, 2)
        return row * 3 + col
    }
    fun addCell(index: Int) {
        if (index !in cells) {
            cells = cells + index
            latestChange(cells)
        }
    }
    Box(
        modifier
            .aspectRatio(1f)
            .onSizeChanged { gridSize = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        cells = emptyList()
                        latestChange(cells)
                        cellAt(start)?.let(::addCell)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        cellAt(change.position)?.let(::addCell)
                    },
                    onDragEnd = {
                        if (submitOnEnd && cells.isNotEmpty()) latestComplete(cells)
                    }
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = size.width / 3f
            fun center(index: Int) = Offset((index % 3 + 0.5f) * step, (index / 3 + 0.5f) * step)
            for (i in 1 until cells.size) {
                drawLine(color = activeColor, start = center(cells[i - 1]), end = center(cells[i]), strokeWidth = step * 0.08f)
            }
            for (index in 0..8) {
                val selected = index in cells
                drawCircle(
                    color = if (selected) activeColor else dotColor,
                    radius = step * (if (selected) 0.11f else 0.06f),
                    center = center(index)
                )
            }
        }
    }
}
