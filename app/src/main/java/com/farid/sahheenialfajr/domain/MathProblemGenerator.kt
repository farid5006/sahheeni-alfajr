package com.farid.sahheenialfajr.domain

import com.farid.sahheenialfajr.model.MathDifficulty
import com.farid.sahheenialfajr.model.MathProblem
import kotlin.random.Random

object MathProblemGenerator {

    fun generate(
        difficulty: MathDifficulty,
        isArabic: Boolean = true,
        random: Random = Random.Default
    ): MathProblem {
        val generated = when (difficulty) {
            MathDifficulty.EASY -> generateEasy(isArabic, random)
            MathDifficulty.MEDIUM -> generateMedium(isArabic, random)
            MathDifficulty.HARD -> generateHard(isArabic, random)
        }
        val options = buildUniqueOptions(generated.answer, difficulty, generated.extraDeltas, random)
        return MathProblem(
            expressionText = generated.expression,
            spokenQuestion = generated.spoken,
            correctAnswer = generated.answer,
            options = options
        )
    }

    private data class GeneratedParts(
        val expression: String,
        val spoken: String,
        val answer: Int,
        val extraDeltas: List<Int> = emptyList()
    )

    private fun generateEasy(isArabic: Boolean, random: Random): GeneratedParts {
        val isAddition = random.nextBoolean()
        val eqMark = if (isArabic) "؟" else "?"
        return if (isAddition) {
            val a = random.nextInt(4, 25)
            val b = random.nextInt(3, 25)
            val ans = a + b
            val spoken = if (isArabic) "كم ناتج $a زائد $b؟" else "What is $a plus $b?"
            GeneratedParts("$a + $b = $eqMark", spoken, ans)
        } else {
            val b = random.nextInt(3, 20)
            val ans = random.nextInt(2, 25)
            val a = ans + b
            val spoken = if (isArabic) "كم ناتج $a ناقص $b؟" else "What is $a minus $b?"
            GeneratedParts("$a - $b = $eqMark", spoken, ans)
        }
    }

    private fun generateMedium(isArabic: Boolean, random: Random): GeneratedParts {
        val eqMark = if (isArabic) "؟" else "?"
        return when (random.nextInt(3)) {
            0 -> {
                val a = random.nextInt(15, 65)
                val b = random.nextInt(12, 48)
                val spoken = if (isArabic) "كم ناتج $a زائد $b؟" else "What is $a plus $b?"
                GeneratedParts("$a + $b = $eqMark", spoken, a + b)
            }
            1 -> {
                val b = random.nextInt(11, 40)
                val ans = random.nextInt(10, 55)
                val a = ans + b
                val spoken = if (isArabic) "كم ناتج $a ناقص $b؟" else "What is $a minus $b?"
                GeneratedParts("$a - $b = $eqMark", spoken, ans)
            }
            else -> {
                val a = random.nextInt(3, 12)
                val b = random.nextInt(3, 11)
                val spoken = if (isArabic) "كم ناتج $a ضرب $b؟" else "What is $a times $b?"
                GeneratedParts(
                    expression = "$a × $b = $eqMark",
                    spoken = spoken,
                    answer = a * b,
                    extraDeltas = listOf(-a, a, -b, b)
                )
            }
        }
    }

    private fun generateHard(isArabic: Boolean, random: Random): GeneratedParts {
        val eqMark = if (isArabic) "؟" else "?"
        return when (random.nextInt(2)) {
            0 -> {
                val a = random.nextInt(4, 12)
                val b = random.nextInt(3, 10)
                val c = random.nextInt(4, 25)
                val ans = a * b + c
                val spoken = if (isArabic) {
                    "كم ناتج $a ضرب $b، ثم زائد $c؟"
                } else {
                    "What is $a times $b, plus $c?"
                }
                GeneratedParts(
                    expression = "($a × $b) + $c = $eqMark",
                    spoken = spoken,
                    answer = ans,
                    extraDeltas = listOf(-a, a, -b, b, -c)
                )
            }
            else -> {
                val a = random.nextInt(5, 13)
                val b = random.nextInt(4, 11)
                val maxSub = (a * b) - 3
                val c = random.nextInt(2, maxOf(3, minOf(25, maxSub)))
                val ans = a * b - c
                val spoken = if (isArabic) {
                    "كم ناتج $a ضرب $b، ثم ناقص $c؟"
                } else {
                    "What is $a times $b, minus $c?"
                }
                GeneratedParts(
                    expression = "($a × $b) - $c = $eqMark",
                    spoken = spoken,
                    answer = ans,
                    extraDeltas = listOf(-a, a, -b, b, c)
                )
            }
        }
    }

    private fun buildUniqueOptions(
        correctAnswer: Int,
        difficulty: MathDifficulty,
        extraDeltas: List<Int>,
        random: Random
    ): List<Int> {
        val baseDeltas = when (difficulty) {
            MathDifficulty.EASY -> listOf(-10, -4, -3, -2, -1, 1, 2, 3, 4, 10)
            MathDifficulty.MEDIUM -> listOf(-10, -6, -4, -3, -2, -1, 1, 2, 3, 4, 6, 10)
            MathDifficulty.HARD -> listOf(-12, -10, -5, -4, -3, -2, -1, 1, 2, 3, 4, 5, 10, 12)
        }
        val candidateDeltas = (extraDeltas + baseDeltas).distinct().shuffled(random)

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
