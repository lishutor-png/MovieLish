package com.example.util

import com.example.data.local.entity.MediaItemEntity
import java.math.BigInteger

/**
 * Natural Alphanumeric Comparator (A-Z with human-friendly numeric handling).
 * Ensures:
 * - Strict alphabetical ordering: e.g. 'g' is followed by 'h', 'i', 'j', etc.
 * - Episodic series ordering: 'Episode 1', 'Episode 2', ... 'Episode 9', 'Episode 10'
 * - Clean case-insensitive comparison
 */
object NaturalOrderComparator {

    private val CHUNK_REGEX = Regex("(\\d+|\\D+)")

    fun compare(str1: String?, str2: String?): Int {
        val s1 = str1?.trim() ?: ""
        val s2 = str2?.trim() ?: ""

        if (s1.isEmpty() && s2.isEmpty()) return 0
        if (s1.isEmpty()) return -1
        if (s2.isEmpty()) return 1

        val chunks1 = CHUNK_REGEX.findAll(s1).map { it.value }.toList()
        val chunks2 = CHUNK_REGEX.findAll(s2).map { it.value }.toList()

        val minLen = minOf(chunks1.size, chunks2.size)
        for (i in 0 until minLen) {
            val c1 = chunks1[i]
            val c2 = chunks2[i]

            val isDigit1 = c1.isNotEmpty() && c1[0].isDigit()
            val isDigit2 = c2.isNotEmpty() && c2[0].isDigit()

            if (isDigit1 && isDigit2) {
                val num1 = c1.toBigIntegerOrNull() ?: BigInteger.ZERO
                val num2 = c2.toBigIntegerOrNull() ?: BigInteger.ZERO
                val numCmp = num1.compareTo(num2)
                if (numCmp != 0) return numCmp
                val lenCmp = c1.length.compareTo(c2.length)
                if (lenCmp != 0) return lenCmp
            } else {
                val strCmp = c1.compareTo(c2, ignoreCase = true)
                if (strCmp != 0) return strCmp
                val caseCmp = c1.compareTo(c2)
                if (caseCmp != 0) return caseCmp
            }
        }

        return chunks1.size.compareTo(chunks2.size).let {
            if (it != 0) it else s1.compareTo(s2)
        }
    }

    fun compareMedia(a: MediaItemEntity, b: MediaItemEntity): Int {
        val titleA = a.title.ifBlank { a.fileUri.substringAfterLast('/') }
        val titleB = b.title.ifBlank { b.fileUri.substringAfterLast('/') }
        return compare(titleA, titleB)
    }
}
