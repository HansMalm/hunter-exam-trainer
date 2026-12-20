package com.hunterexam.backend.dto;

import lombok.Getter;

/**
 * Response containing dashboard statistics for the authenticated user.
 * <p>
 * Includes the number of mock exams and the best one's correct answers
 * out of its questions (0 of 0 without exams).
 */
@Getter
public class DashboardResponse {

    private long mockExams;
    private long bestCorrectAnswers;
    private long bestTotalQuestions;

    public DashboardResponse(
            long mockExams,
            long bestCorrectAnswers,
            long bestTotalQuestions
    ) {
        this.mockExams = mockExams;
        this.bestCorrectAnswers = bestCorrectAnswers;
        this.bestTotalQuestions = bestTotalQuestions;
    }
}
