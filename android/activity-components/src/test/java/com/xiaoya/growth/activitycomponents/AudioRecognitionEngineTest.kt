package com.xiaoya.growth.activitycomponents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioRecognitionEngineTest {

    private fun rounds(n: Int) = (1..n).map { i ->
        AudioRound(
            roundId = "r$i",
            audio = "file:///a$i.mp3",
            options = listOf(
                AudioOption("a$i", "file:///a$i.jpg"),
                AudioOption("b$i", "file:///b$i.jpg"),
            ),
            correctOptionId = "a$i",
        )
    }

    @Test
    fun `all rounds correct finishes`() {
        val engine = AudioRecognitionEngine(rounds(2))
        assertEquals(AudioAnswer.ADVANCED, engine.answer("a1"))
        assertFalse(engine.isComplete)
        assertEquals(AudioAnswer.FINISHED, engine.answer("a2"))
        assertTrue(engine.isComplete)
        assertEquals(2, engine.correctCount)
        assertEquals(0, engine.wrongAttempts)
        assertEquals(1.0, engine.firstTryAccuracy, 0.0001)
    }

    @Test
    fun `wrong answer stays on same round and can retry`() {
        val engine = AudioRecognitionEngine(rounds(2))
        assertEquals(AudioAnswer.WRONG, engine.answer("b1"))
        assertEquals(0, engine.index)
        assertEquals(1, engine.wrongAttempts)
        assertEquals(0, engine.correctCount)
        assertEquals(AudioAnswer.ADVANCED, engine.answer("a1"))
        assertEquals(1, engine.index)
    }

    @Test
    fun `accuracy reflects retries`() {
        val engine = AudioRecognitionEngine(rounds(2))
        engine.answer("b1")
        engine.answer("a1")
        engine.answer("a2")
        assertEquals(2, engine.correctCount)
        assertEquals(3, engine.totalAttempts)
        assertEquals(2.0 / 3.0, engine.firstTryAccuracy, 0.0001)
    }

    @Test
    fun `empty rounds never completes`() {
        val engine = AudioRecognitionEngine(emptyList())
        assertFalse(engine.isComplete)
        assertEquals(AudioAnswer.NO_ROUND, engine.answer("x"))
    }
}
