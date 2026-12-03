package com.xiaoya.growth.activitycomponents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VocabularyCardEngineTest {

    @Test
    fun allSeenCompletes() {
        val e = VocabularyCardEngine(listOf(VocabItem("a", "Apple"), VocabItem("b", "Banana")))
        assertFalse(e.markSeenAndNext())
        assertEquals(1, e.index)
        assertTrue(e.markSeenAndNext())
        assertTrue(e.isComplete)
    }

    @Test
    fun emptyNeverComplete() {
        val e = VocabularyCardEngine(emptyList())
        assertFalse(e.markSeenAndNext())
        assertFalse(e.isComplete)
    }

    @Test
    fun singleItemCompletesOnFirst() {
        val e = VocabularyCardEngine(listOf(VocabItem("a", "Apple")))
        assertTrue(e.markSeenAndNext())
        assertEquals(0, e.index)
    }
}