package com.xiaoya.growth.activitycomponents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizEngineTest {

    private fun questions(n: Int) = (1..n).map { i ->
        QuizQuestion(
            questionId = "q$i",
            text = "题目$i",
            options = listOf(QuizOption("a$i", "正确"), QuizOption("b$i", "错误")),
            correctOptionId = "a$i",
        )
    }

    @Test
    fun `wrong answer still advances`() {
        val engine = QuizEngine(questions(2))
        assertEquals(QuizAnswer.WRONG, engine.answer("b1"))
        assertEquals(1, engine.index)
        assertEquals(0, engine.correctCount)
        assertEquals(1, engine.answeredCount)
    }

    @Test
    fun `all answered completes and reports accuracy`() {
        val engine = QuizEngine(questions(2), minScore = 0.75)
        engine.answer("a1")
        assertEquals(QuizAnswer.FINISHED, engine.answer("b2"))
        assertTrue(engine.isComplete)
        assertEquals(1, engine.correctCount)
        assertEquals(0.5, engine.accuracy, 0.0001)
        assertFalse(engine.isPassed)
    }

    @Test
    fun `passes when accuracy reaches minScore`() {
        val engine = QuizEngine(questions(4), minScore = 0.75)
        engine.answer("a1"); engine.answer("a2"); engine.answer("a3"); engine.answer("b4")
        assertTrue(engine.isComplete)
        assertEquals(3, engine.correctCount)
        assertTrue(engine.isPassed)
    }

    @Test
    fun `same question cannot be answered twice`() {
        val engine = QuizEngine(questions(1))
        assertEquals(QuizAnswer.FINISHED, engine.answer("a1"))
        assertEquals(QuizAnswer.NO_QUESTION, engine.answer("a1"))
    }

    @Test
    fun `empty quiz never completes`() {
        val engine = QuizEngine(emptyList())
        assertEquals(QuizAnswer.NO_QUESTION, engine.answer("a"))
        assertFalse(engine.isComplete)
        assertFalse(engine.isPassed)
    }
}
