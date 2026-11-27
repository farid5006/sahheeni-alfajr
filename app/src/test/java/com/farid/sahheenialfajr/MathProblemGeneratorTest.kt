package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.domain.MathProblemGenerator
import com.farid.sahheenialfajr.model.MathDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathProblemGeneratorTest {

    @Test
    fun `every difficulty generates 4 unique positive options including the correct answer`() {
        val rng = Random(42)
        for (difficulty in MathDifficulty.entries) {
            repeat(100) {
                val problem = MathProblemGenerator.generate(difficulty, rng)
                assertEquals(4, problem.options.size)
                assertEquals(4, problem.options.distinct().size)
                assertTrue(problem.options.all { it > 0 })
                assertTrue(problem.correctAnswer in problem.options)
                assertTrue(problem.expressionText.isNotBlank())
                assertTrue(problem.spokenArabicQuestion.startsWith("كم ناتج"))
            }
        }
    }
}
