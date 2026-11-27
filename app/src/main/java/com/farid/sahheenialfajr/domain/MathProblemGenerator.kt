package com.farid.sahheenialfajr.domain

import com.farid.sahheenialfajr.model.MathDifficulty
import com.farid.sahheenialfajr.model.MathProblem
import kotlin.random.Random

object MathProblemGenerator {

    fun generate(difficulty: MathDifficulty, random: Random = Random.Default): MathProblem {
        val (expression, spoken, answer) = when (difficulty) {
            MathDifficulty.EASY -> generateEasy(random)
            MathDifficulty.MEDIUM -> generateMedium(random)
            MathDifficulty.HARD -> generateHard(random)
        }
        val options = buildUniqueOptions(answer, difficulty, random)
        return MathProblem(
            expressionText = expression,
            spokenArabicQuestion = spoken,
            correctAnswer = answer,
            options = options
        )
    }

    private fun generateEasy(random: Random): Triple<String, String, Int> {
        val isAddition = random.nextBoolean()
        return if (isAddition) {
            val a = random.nextInt(4, 25)
            val b = random.nextInt(3, 25)
            val ans = a + b
            Triple("$a + $b = ؟", "كم ناتج $a زائد $b؟", ans)
        } else {
            val b = random.nextInt(3, 20)
            val ans = random.nextInt(2, 25)
            val a = ans + b
            Triple("$a - $b = ؟", "كم ناتج $a ناقص $b؟", ans)
        }
    }

    private fun generateMedium(random: Random): Triple<String, String, Int> {
        return when (random.nextInt(3)) {
            0 -> {
                val a = random.nextInt(15, 65)
                val b = random.nextInt(12, 48)
                Triple("$a + $b = ؟", "كم ناتج $a زائد $b؟", a + b)
            }
            1 -> {
                val b = random.nextInt(11, 40)
                val ans = random.nextInt(10, 55)
                val a = ans + b
                Triple("$a - $b = ؟", "كم ناتج $a ناقص $b؟", ans)
            }
            else -> {
                val a = random.nextInt(3, 12)
                val b = random.nextInt(3, 11)
                Triple("$a × $b = ؟", "كم ناتج $a ضرب $b؟", a * b)
            }
        }
    }

    private fun generateHard(random: Random): Triple<String, String, Int> {
        return when (random.nextInt(2)) {
            0 -> {
                val a = random.nextInt(4, 12)
                val b = random.nextInt(3, 10)
                val c = random.nextInt(4, 25)
                val ans = a * b + c
                Triple("($a × $b) + $c = ؟", "كم ناتج $a ضرب $b، ثم زائد $c؟", ans)
            }
            else -> {
                val a = random.nextInt(5, 13)
                val b = random.nextInt(4, 11)
                val maxSub = (a * b) - 3
                val c = random.nextInt(2, maxOf(3, minOf(25, maxSub)))
                val ans = a * b - c
                Triple("($a × $b) - $c = ؟", "كم ناتج $a ضرب $b، ثم ناقص $c؟", ans)
            }
        }
    }

    private fun buildUniqueOptions(
        correctAnswer: Int,
        difficulty: MathDifficulty,
        random: Random
    ): List<Int> {
        val candidateDeltas = when (difficulty) {
            MathDifficulty.EASY -> listOf(-10, -4, -3, -2, -1, 1, 2, 3, 4, 10)
            MathDifficulty.MEDIUM -> listOf(-10, -6, -4, -3, -2, -1, 1, 2, 3, 4, 6, 10)
            MathDifficulty.HARD -> listOf(-12, -10, -5, -4, -3, -2, -1, 1, 2, 3, 4, 5, 10, 12)
        }.shuffled(random)

        val options = linkedSetOf(correctAnswer)
        for (delta in candidateDeltas) {
            if (options.size >= 4) break
            val distractor = correctAnswer + delta
            if (distractor > 0) {
                options.add(distractor)
            }
        }
        var fallbackOffset = 1
        while (options.size < 4) {
            val candidate = correctAnswer + fallbackOffset
            if (candidate > 0) {
                options.add(candidate)
            }
            fallbackOffset++
        }
        return options.toList().shuffled(random)
    }
}
