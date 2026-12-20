package com.hunterexam.backend.dto;

import lombok.Getter;

/**
 * Response containing dashboard statistics for the authenticated user.
 * <p>
 * Includes the number of mock exams and the best score.
 */
@Getter
public class DashboardResponse {

    private long mockExams;
    private long bestScore;

    public DashboardResponse(
            long mockExams,
            long bestScore
    ) {
        this.mockExams = mockExams;
        this.bestScore = bestScore;
    }
}
