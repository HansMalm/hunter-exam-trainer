package com.hunterexam.backend.domain;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The mock exam rules, following the real exam: how many questions an exam
 * has, how many must be correct to pass, and how long it lasts.
 * <p>
 * Read from {@code app.exam.*} in {@code application.properties}, which the
 * host can override with environment variables, so the owners can follow a
 * change in the real exam without a code change. This is the only place the
 * numbers live: starting an exam, the result page, the admin's "Godkänd" /
 * "Ej godkänd" and the participant's recent results all read from here.
 *
 * @param totalQuestions     questions in a mock exam
 * @param passCorrectAnswers correct answers needed to pass
 * @param timeLimitMinutes   how long a mock exam lasts, from its start
 */
@ConfigurationProperties("app.exam")
public record ExamRules(int totalQuestions, int passCorrectAnswers, int timeLimitMinutes) {

    public ExamRules {
        if (totalQuestions <= 0 || passCorrectAnswers <= 0
                || passCorrectAnswers > totalQuestions || timeLimitMinutes <= 0) {
            throw new IllegalArgumentException(
                    "Invalid exam rules: app.exam.total-questions=" + totalQuestions
                    + ", app.exam.pass-correct-answers=" + passCorrectAnswers
                    + ", app.exam.time-limit-minutes=" + timeLimitMinutes);
        }
    }

    /**
     * True only when the exam has the configured number of questions and at
     * least the configured number are correct. An exam with a different
     * question count never counts as passed.
     */
    public boolean isPassed(long correctAnswers, long questionsInExam) {
        return questionsInExam == totalQuestions
            && correctAnswers >= passCorrectAnswers;
    }
}
