package com.mathrush.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Represents a math question in the game.
 */
public class Question {
    private final int operand1;
    private final int operand2;
    private final String operator;
    private final int correctAnswer;
    private final String questionText;
    private final List<Integer> answerOptions;

    public Question(int operand1, int operand2, String operator) {
        this.operand1 = operand1;
        this.operand2 = operand2;
        this.operator = operator;
        this.correctAnswer = calculateAnswer(operand1, operand2, operator);
        this.questionText = operand1 + " " + operator + " " + operand2;
        this.answerOptions = generateAnswerOptions(this.correctAnswer);
    }
    
    private List<Integer> generateAnswerOptions(int correctAnswer) {
        Random random = new Random();
        List<Integer> options = new ArrayList<>();
        options.add(correctAnswer); // Add correct answer
        
        // Generate 5 wrong answers within ±20 range
        int attempts = 0;
        while (options.size() < 6 && attempts < 100) {
            int wrongAnswer = correctAnswer + random.nextInt(41) - 20; // Range: correctAnswer ± 20
            // Ensure it's different from correct answer and not already in the list
            if (wrongAnswer != correctAnswer && !options.contains(wrongAnswer)) {
                options.add(wrongAnswer);
            }
            attempts++;
        }
        
        // If we couldn't generate enough unique options, fill with variations
        while (options.size() < 6) {
            int variation = correctAnswer + (options.size() - 1) * 10 - 20;
            if (!options.contains(variation)) {
                options.add(variation);
            } else {
                options.add(correctAnswer + options.size() * 5);
            }
        }
        
        // Shuffle the options so correct answer isn't always first
        Collections.shuffle(options);
        return options;
    }

    private int calculateAnswer(int op1, int op2, String op) {
        switch (op) {
            case "+":
                return op1 + op2;
            case "-":
                return op1 - op2;
            case "*":
                return op1 * op2;
            case "/":
                if (op2 == 0) {
                    throw new IllegalArgumentException("Division by zero");
                }
                return op1 / op2;
            default:
                throw new IllegalArgumentException("Unknown operator: " + op);
        }
    }

    public int getOperand1() {
        return operand1;
    }

    public int getOperand2() {
        return operand2;
    }

    public String getOperator() {
        return operator;
    }

    public int getCorrectAnswer() {
        return correctAnswer;
    }

    public String getQuestionText() {
        return questionText;
    }

    public boolean isCorrect(int answer) {
        return answer == correctAnswer;
    }
    
    public List<Integer> getAnswerOptions() {
        return new ArrayList<>(answerOptions);
    }

    @Override
    public String toString() {
        return questionText + " = " + correctAnswer;
    }
}

