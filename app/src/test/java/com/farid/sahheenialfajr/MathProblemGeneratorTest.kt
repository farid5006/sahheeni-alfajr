package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.domain.MathProblemGenerator
import com.farid.sahheenialfajr.model.MathDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathProblemGeneratorTest {

    @Test
    fun `every difficulty generates 4 unique positive options in Arabic and English`() {
        val rng = Random(42)
        for (difficulty in MathDifficulty.entries) {
            repeat(100) {
                val arProblem = MathProblemGenerator.generate(difficulty, isArabic = true, random = rng)
                assertEquals(4, arProblem.options.size)
                assertEquals(4, arProblem.options.distinct().size)
                assertTrue(arProblem.options.all { it > 0 })
                assertTrue(arProblem.correctAnswer in arProblem.options)
                assertTrue(arProblem.expressionText.isNotBlank())
                assertTrue(arProblem.spokenQuestion.startsWith("كم ناتج"))

                val enProblem = MathProblemGenerator.generate(difficulty, isArabic = false, random = rng)
                assertEquals(4, enProblem.options.size)
                assertEquals(4, enProblem.options.distinct().size)
                assertTrue(enProblem.options.all { it > 0 })
                assertTrue(enProblem.correctAnswer in enProblem.options)
                assertTrue(enProblem.spokenQuestion.startsWith("What is"))
            }
        }
    }
}
