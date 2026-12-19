package com.hunterexam.backend.entity;

/**
 * The kind of round an {@link Attempt} is.
 * <p>
 * SUBJECT_PRACTICE is one subject, RANDOM_PRACTICE mixes subjects,
 * WEAK_PRACTICE repeats the questions the student last answered wrong, and
 * MOCK_EXAM is a timed exam. They are stored as text ("SUBJECT_PRACTICE"), so
 * reordering the enum can't change old rows.
 */
public enum AttemptType {
    SUBJECT_PRACTICE,
    RANDOM_PRACTICE,
    WEAK_PRACTICE,
    MOCK_EXAM
}
