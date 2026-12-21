package com.hunterexam.backend.exception;

/**
 * Thrown when a mock exam that is no longer running is answered, submitted
 * or abandoned.
 * <p>
 * Extends {@link ConflictException}, so it is an HTTP 409. Its {@code code}
 * tells the frontend whether the exam has a result: it was submitted and
 * scored, or it ended without a score (abandoned, out of time, or closed
 * because the student started a new exam).
 */
public class ExamAlreadyEndedException extends ConflictException {

    public static final String CODE_SUBMITTED = "EXAM_ALREADY_SUBMITTED";
    public static final String CODE_ENDED = "EXAM_ALREADY_ENDED";

    private final String code;

    public ExamAlreadyEndedException(boolean scored) {
        super(scored
                ? "This mock exam has already been submitted."
                : "This mock exam has already ended without a result.");
        this.code = scored ? CODE_SUBMITTED : CODE_ENDED;
    }

    public String getCode() {
        return code;
    }
}
