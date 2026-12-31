package com.example.novastream.download

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/**
 * Le type de verrou de l'espace privé. [PrivateLockType.DEVICE] est le verrou de l'écran du téléphone (comportement
 * historique) ; les trois autres sont définis dans l'application, sans lien avec le verrou du téléphone.
 */
enum class PrivateLockType { DEVICE, PIN, PATTERN, PASSWORD }

/** Le type gardé dans les préférences ; sans valeur connue, le verrou du téléphone. */
fun parsePrivateLockType(raw: String?): PrivateLockType =
    PrivateLockType.entries.firstOrNull { it.name == raw } ?: PrivateLockType.DEVICE

/** Un schéma : au moins 4 points, tous distincts, dans la grille 3 × 3 (points numérotés de 0 à 8). */
fun isValidPrivatePattern(cells: List<Int>): Boolean =
    cells.size in 4..9 && cells.all { it in 0..8 } && cells.toSet().size == cells.size

/** Le schéma tel qu'il est gardé et vérifié : les numéros de points séparés par des virgules ; null s'il est invalide. */
fun serializePattern(cells: List<Int>): String? =
    if (isValidPrivatePattern(cells)) cells.joinToString(",") else null

/** Rend les points d'un schéma sérialisé ; null si le texte n'est pas un schéma valable. */
fun parsePattern(raw: String): List<Int>? {
    if (raw.isBlank()) return null
    val cells = ArrayList<Int>()
    for (part in raw.split(',')) {
        val cell = part.trim().toIntOrNull() ?: return null
        cells.add(cell)
    }
    return if (isValidPrivatePattern(cells)) cells else null
}

/** Un code PIN : 4 à 32 chiffres, rien d'autre. */
fun isValidPrivatePin(value: String): Boolean = value.length in 4..32 && value.all { it in '0'..'9' }

/** Un mot de passe : 4 à 64 caractères, sans retour à la ligne ni tabulation. */
fun isValidPrivatePassword(value: String): Boolean =
    value.length in 4..64 && value.none { it == '\n' || it == '\r' || it == '\t' }

private const val SALT_BYTES = 16

/** Un sel aléatoire nouveau, écrit en hexadécimal. */
fun privateLockSalt(): String {
    val salt = ByteArray(SALT_BYTES)
    SecureRandom().nextBytes(salt)
    return hex(salt)
}

/**
 * L'empreinte d'un secret avec son sel : PBKDF2 quand l'appareil la connaît, sinon un SHA-256 salé. Le secret lui-même
 * n'est jamais gardé ; seule cette empreinte est rangée dans les préférences privées de l'application.
 */
fun privateLockHash(secret: String, saltHex: String): String = try {
    val spec = PBEKeySpec(secret.toCharArray(), bytesOfHex(saltHex), 30_000, 256)
    "p2:" + hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
} catch (unsupported: Exception) {
    "s1:" + hex(MessageDigest.getInstance("SHA-256").digest((saltHex + ":" + secret).toByteArray(Charsets.UTF_8)))
}

/** Vrai si [value] correspond à l'empreinte gardée (comparaison à temps constant). */
fun verifyPrivateLock(value: String, saltHex: String, expectedHex: String): Boolean {
    if (saltHex.isBlank() || expectedHex.isBlank()) return false
    val actual = privateLockHash(value, saltHex)
    if (actual.length != expectedHex.length) return false
    var difference = 0
    for (index in actual.indices) difference = difference or (actual[index].code xor expectedHex[index].code)
    return difference == 0
}

private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

private fun bytesOfHex(hexText: String): ByteArray {
    val clean = hexText.trim()
    val bytes = ByteArray(clean.length / 2)
    for (index in bytes.indices) {
        bytes[index] = ((Character.digit(clean[index * 2], 16) shl 4) + Character.digit(clean[index * 2 + 1], 16)).toByte()
    }
    return bytes
}
