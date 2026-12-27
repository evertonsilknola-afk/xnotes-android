package com.xnotes.core.vocab

/** A word or passage kept to study. [known] is set once the study cards mark it learned. */
data class VocabEntry(val word: String, val meaning: String, val added: Long, val known: Boolean = false)

/** The rules of the vocabulary list, apart from where it is stored. */
object Vocabulary {
    /** Longer selections are passages, not vocabulary: they are copied or marked without asking. */
    const val MAX_LENGTH = 200

    private val SPACES = Regex("\\s+")
    private val EDGES = charArrayOf('.', ',', ';', ':', '!', '?', '"', '\'', '(', ')', '[', ']', '“', '”', '‘', '’')

    /** [raw] as a list word: one line, without the punctuation around it; null when nothing fit to keep is left. */
    fun clean(raw: String): String? {
        // PDF lines may end in a hyphenated half word.
        val joined = raw.replace("-\r\n", "").replace("-\n", "").replace("\u00AD", "")
        val word = joined.replace(SPACES, " ").trim().trim(*EDGES).trim()
        return word.takeIf { it.length in 1..MAX_LENGTH && it.any(Char::isLetter) }
    }

    /**
     * [list] with [word] first. A word already there (ignoring case) is not doubled: it keeps its
     * date, takes a new [meaning] when one is given, and returns to study.
     */
    fun add(list: List<VocabEntry>, word: String, meaning: String, now: Long): List<VocabEntry> {
        val old = list.firstOrNull { it.word.equals(word, ignoreCase = true) }
        val entry = VocabEntry(word, meaning.trim().ifEmpty { old?.meaning.orEmpty() }, old?.added ?: now)
        return listOf(entry) + list.filterNot { it.word.equals(word, ignoreCase = true) }
    }

    /** Tab-separated lines, word then meaning, as Anki and spreadsheets import them. */
    fun export(list: List<VocabEntry>): String =
        list.joinToString("\n") { "${flat(it.word)}\t${flat(it.meaning)}" }

    private fun flat(s: String) = s.replace(SPACES, " ").trim()
}
