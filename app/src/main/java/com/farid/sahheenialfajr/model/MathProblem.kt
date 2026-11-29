package com.farid.sahheenialfajr.model

enum class MathDifficulty(
    val key: String,
    val arabicLabel: String,
    val englishLabel: String
) {
    EASY("easy", "سهل (جمع وطرح بسيط)", "Easy (basic addition & subtraction)"),
    MEDIUM("medium", "متوسط (جمع وطرح وضرب خفيف)", "Medium (addition, subtraction & light multiplication)"),
    HARD("hard", "صعب (عمليات متعددة)", "Hard (multi-step arithmetic)");

    fun displayLabel(isArabic: Boolean): String = if (isArabic) arabicLabel else englishLabel

    companion object {
        fun fromKey(key: String?): MathDifficulty =
            entries.firstOrNull { it.key == key } ?: EASY
    }
}

data class MathProblem(
    val expressionText: String,
    val spokenQuestion: String,
    val correctAnswer: Int,
    val options: List<Int>
)
