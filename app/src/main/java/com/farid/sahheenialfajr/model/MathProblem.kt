package com.farid.sahheenialfajr.model

enum class MathDifficulty(val key: String, val arabicLabel: String) {
    EASY("easy", "سهل (جمع وطرح بسيط)"),
    MEDIUM("medium", "متوسط (جمع وطرح وضرب خفيف)"),
    HARD("hard", "صعب (عمليات متعددة)");

    companion object {
        fun fromKey(key: String?): MathDifficulty =
            entries.firstOrNull { it.key == key } ?: EASY
    }
}

data class MathProblem(
    val expressionText: String,
    val spokenArabicQuestion: String,
    val correctAnswer: Int,
    val options: List<Int>
)
