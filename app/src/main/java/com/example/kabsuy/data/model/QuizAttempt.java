package com.example.kabsuy.data.model;

import java.util.Date;

/** A finished quiz. Stored at users/{uid}/studySets/{id}/quizAttempts/{attemptId}. */
public class QuizAttempt {

    public int score;
    public int total;
    public Date createdAt;

    public QuizAttempt() {
    }

    public QuizAttempt(int score, int total, Date createdAt) {
        this.score = score;
        this.total = total;
        this.createdAt = createdAt;
    }
}
