package com.mathrush.game;

import com.mathrush.model.Question;
import java.util.Random;

/**
 * Generates random arithmetic questions for the game.
 */
public class QuestionGenerator {
    private final Random random = new Random();
    private static final String[] OPERATORS = { "+", "-", "*" };

    /**
     * Generates a random arithmetic question.
     * 
     * @return a new Question object
     */
    public Question generateQuestion() {
        String operator = OPERATORS[random.nextInt(OPERATORS.length)];
        int operand1, operand2;

        switch (operator) {
            case "+":
                operand1 = random.nextInt(50) + 1; // 1-50
                operand2 = random.nextInt(50) + 1; // 1-50
                break;
            case "-":
                operand1 = random.nextInt(50) + 20; // 20-70
                operand2 = random.nextInt(operand1) + 1; // 1 to operand1
                break;
            case "*":
                operand1 = random.nextInt(12) + 1; // 1-12
                operand2 = random.nextInt(12) + 1; // 1-12
                break;
            default:
                operand1 = random.nextInt(50) + 1;
                operand2 = random.nextInt(50) + 1;
        }

        return new Question(operand1, operand2, operator);
    }
}
