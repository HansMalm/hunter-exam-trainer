package com.hunterexam.backend.dto;

import lombok.Getter;

import java.util.List;

@Getter
public class ExamStartResponse {

    private Long attemptId;

    private List<QuestionResponse> questions;

    /** How long the exam lasts, so the exam page counts down from the same limit. */
    private int timeLimitMinutes;

    public ExamStartResponse(Long attemptId, List<QuestionResponse> questions, int timeLimitMinutes) {
        this.attemptId = attemptId;
        this.questions = questions;
        this.timeLimitMinutes = timeLimitMinutes;
    }

}
