package com.xnotes.core.vocab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VocabularyTest {
    @Test fun cleansPunctuationAndLineBreaks() {
        assertEquals("notebook", Vocabulary.clean("  “note-\nbook,” "))
        assertEquals("give up", Vocabulary.clean("give\nup."))
        assertNull(Vocabulary.clean(" 123 "))
        assertNull(Vocabulary.clean("a".repeat(Vocabulary.MAX_LENGTH + 1)))
    }

    @Test fun addingAgainDoesNotDouble() {
        val first = Vocabulary.add(emptyList(), "House", "casa", 1)
        val again = Vocabulary.add(first, "house", "", 2)
        assertEquals(listOf(VocabEntry("house", "casa", 1)), again)
    }

    @Test fun exportsTabSeparated() {
        assertEquals("a\tb c", Vocabulary.export(listOf(VocabEntry("a", "b\nc", 0))))
    }
}
