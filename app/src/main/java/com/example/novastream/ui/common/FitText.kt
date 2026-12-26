package com.example.novastream.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Texte sur une seule ligne qui n'est jamais coupé (« … ») : si la place manque, la police rétrécit par petits pas
 * jusqu'à [minFontSize]. Sert au texte d'invite « Recherchez ou entrez une URL », que l'on veut lire en entier
 * même sur un petit écran.
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    minFontSize: TextUnit = 10.sp
) {
    val baseSize = if (style.fontSize == TextUnit.Unspecified) 16.sp else style.fontSize
    var fontSize by remember(text, baseSize) { mutableStateOf(baseSize) }
    var fitted by remember(text, baseSize) { mutableStateOf(false) }
    Text(
        text = text,
        // Rien n'est dessiné tant que la taille n'est pas trouvée : pas de clignotement du texte trop grand.
        modifier = modifier.fillMaxWidth().drawWithContent { if (fitted) drawContent() },
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        style = style,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && fontSize.value > minFontSize.value) {
                fontSize = (fontSize.value * 0.92f).coerceAtLeast(minFontSize.value).sp
            } else {
                fitted = true
            }
        }
    )
}
