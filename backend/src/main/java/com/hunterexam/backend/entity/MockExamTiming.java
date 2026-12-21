package com.hunterexam.backend.entity;

/**
 * Timing constants for a mock exam that are not exam rules. The time limit
 * itself is configurable ({@code ExamRules}); each exam saves its own answer
 * deadline when it starts ({@link Attempt#getAnswerDeadline()}).
 */
public final class MockExamTiming {

    /** Extra time after the limit, so a submit that arrives a little late still counts. */
    public static final long GRACE_MINUTES = 2;

    /**
     * The answer window of exams started before each exam saved its own
     * deadline: the 60-minute limit of that time plus the grace period.
     * History, not a setting: it never changes.
     */
    public static final long LEGACY_ANSWER_WINDOW_MINUTES = 62;

    private MockExamTiming() {
        // Only constants; no instances.
    }
}
