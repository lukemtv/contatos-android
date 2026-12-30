package com.orion.contacts.util

/**
 * Local phone normalization. No network lookups, no Google libphonenumber dependency.
 * Handles the common cases we need for dedupe/search:
 * - strips spaces, dashes, parentheses, dots
 * - preserves leading '+'
 * - maps 00 prefix to '+'
 */
object PhoneNormalizer {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val plus = trimmed.startsWith("+")
        val digits = buildString {
            for (c in trimmed) if (c.isDigit()) append(c)
        }
        if (digits.isEmpty()) return ""
        return when {
            plus -> "+$digits"
            trimmed.startsWith("00") && digits.length > 2 -> "+${digits.drop(2)}"
            else -> digits
        }
    }

    /** Compare two numbers by normalized form. */
    fun equivalent(a: String, b: String): Boolean {
        val na = normalize(a)
        val nb = normalize(b)
        if (na.isBlank() || nb.isBlank()) return false
        if (na == nb) return true
        // Tolerate local-vs-international (last 8-9 digits) to catch common dupes.
        val ta = na.trimStart('+').takeLast(9)
        val tb = nb.trimStart('+').takeLast(9)
        return ta.length >= 8 && ta == tb
    }
}
