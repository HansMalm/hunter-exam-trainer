package com.hunterexam.backend.exception;

/**
 * Thrown when a mock exam is submitted after its time limit (plus grace period).
 * <p>
 * Extends {@link IllegalArgumentException} and becomes an HTTP 400, with a
 * code the frontend can translate. It has its own class so that
 * {@code ExamService.submitExam} can keep its database changes (closing the
 * exam) when this is thrown, while any other error rolls them back.
 */
public class ExamTimeLimitExceededException extends IllegalArgumentException {

    public static final String CODE = "EXAM_TIME_EXPIRED";

    public ExamTimeLimitExceededException(String message) {
        super(message);
    }
}
