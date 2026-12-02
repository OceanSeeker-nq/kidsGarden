package com.xiaoya.growth.engine.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressEvaluatorTest {

    private val eval = ProgressEvaluator()
    private fun outcome(code: String, done: Boolean, score: Double? = null, required: Boolean = true) =
        ActivityOutcome(code, required, done, score)

    @Test
    fun allRequired() {
        val rule = TaskRule("ALL_REQUIRED")
        val partial = eval.evaluate(rule, listOf(outcome("a", true, 0.8), outcome("b", false)))
        assertFalse(partial.completed)
        assertEquals(0.5, partial.progressValue, 1e-9)
        assertEquals(1, partial.completedRequiredCount)
        assertEquals(2, partial.totalRequiredCount)

        val full = eval.evaluate(rule, listOf(outcome("a", true, 0.8), outcome("b", true, 0.6)))
        assertTrue(full.completed)
        assertEquals(0.7, full.score!!, 1e-9)
    }

    @Test
    fun minScore() {
        val rule = TaskRule("MIN_SCORE", minScore = 0.75)
        val low = eval.evaluate(rule, listOf(outcome("a", true, 0.5), outcome("b", true, 0.5)))
        assertFalse(low.completed)
        val high = eval.evaluate(rule, listOf(outcome("a", true, 0.9), outcome("b", true, 0.8)))
        assertTrue(high.completed)
    }

    @Test
    fun threshold() {
        val rule = TaskRule("THRESHOLD", minCompletedActivities = 2)
        assertFalse(eval.evaluate(rule, listOf(outcome("a", true), outcome("b", false), outcome("c", false))).completed)
        assertTrue(eval.evaluate(rule, listOf(outcome("a", true), outcome("b", true), outcome("c", false))).completed)
    }

    @Test
    fun optionalActivitiesIgnoredForRequiredCounts() {
        val rule = TaskRule("ALL_REQUIRED")
        val r = eval.evaluate(rule, listOf(outcome("a", true, required = true), outcome("opt", false, required = false)))
        assertTrue(r.completed)
        assertEquals(1, r.totalRequiredCount)
    }

    @Test
    fun completionRateSkippedAndCancelled() {
        // COMPLETED, SKIPPED, CANCELLED, AVAILABLE → 分母 3（剔除 CANCELLED），分子 1
        val rate = eval.completionRate(listOf("COMPLETED", "SKIPPED", "CANCELLED", "AVAILABLE"))
        assertEquals(1.0 / 3.0, rate, 1e-9)
        assertEquals(0.0, eval.completionRate(emptyList()), 1e-9)
    }
}