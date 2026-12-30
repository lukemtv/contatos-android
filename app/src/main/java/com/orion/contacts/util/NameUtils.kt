package com.orion.contacts.util

import java.text.Normalizer
import java.util.Locale

object NameUtils {
    private val combiningMarks = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonLetterOrDigit = Regex("[^\\p{L}\\p{Nd}\\s]")

    fun fold(input: String): String {
        if (input.isBlank()) return ""
        val nfd = Normalizer.normalize(input, Normalizer.Form.NFD)
        val noMarks = combiningMarks.replace(nfd, "")
        return nonLetterOrDigit.replace(noMarks, " ")
            .lowercase(Locale.ROOT)
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            prev.indices.forEach { prev[it] = curr[it] }
        }
        return prev[b.length]
    }

    /** 0.0 = different, 1.0 = identical (after folding). */
    fun similarity(a: String, b: String): Double {
        val fa = fold(a)
        val fb = fold(b)
        if (fa.isEmpty() && fb.isEmpty()) return 1.0
        if (fa.isEmpty() || fb.isEmpty()) return 0.0
        val max = maxOf(fa.length, fb.length)
        return 1.0 - (levenshtein(fa, fb).toDouble() / max.toDouble())
    }
}
