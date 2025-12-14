package com.mathrush.app.model

import com.google.gson.annotations.SerializedName

/**
 * Represents a math question in the game.
 */
data class Question(
    @SerializedName("operand1") val operand1: Int,
    @SerializedName("operand2") val operand2: Int,
    @SerializedName("operator") val operator: String,
    @SerializedName("correctAnswer") val correctAnswer: Int,
    @SerializedName("questionText") val questionText: String,
    @SerializedName("answerOptions") val answerOptions: List<Int>? = null
) {
    fun isCorrect(answer: Int): Boolean {
        return answer == correctAnswer
    }
}
