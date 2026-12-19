package com.hunterexam.backend.service;

import com.hunterexam.backend.dto.ProgressOverTimeResponse;
import com.hunterexam.backend.dto.SubjectPerformanceResponse;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.QuestionRepository;
import com.hunterexam.backend.repository.SubjectRepository;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.repository.projection.CountedAnswer;
import com.hunterexam.backend.repository.projection.SubjectQuestionCount;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Question-mastery statistics, shared by the student's Statistics page and the
 * admin's Learner Progress, so both always show the same numbers.
 *
 * <h2>What counts as mastered</h2>
 * A question is mastered when the student's <b>latest counted answer</b> to it
 * is correct: a first correct answer masters it, a later wrong answer un-
 * masters it, a later correct answer masters it again, and an unanswered
 * question is never mastered. Repeated correct answers never count twice —
 * each question contributes at most one mastered question. Answers are ordered
 * by {@code answered_at}, with the persisted answer id as a stable tie-break
 * for equal timestamps, so "latest" is well defined.
 *
 * <h2>Which answers count</h2>
 * Exactly the eligibility rule the statistics have always used, held in one
 * place by {@code AttemptQuestionRepository.findCountedAnswers}: every practice
 * answer, plus a mock exam's answers when the exam was scored, or when it
 * ended without a result and the answer was given inside the exam's answer
 * window (start + 60 minutes + 2 minutes grace). Answers of exams still
 * open and answers given after that window never count.
 *
 * <h2>Denominators</h2>
 * Per subject: the subject's questions in the bank <b>right now</b>, whether or
 * not the student has answered them, so a subject with no answers reads
 * "0 mastered of N" and a subject with no questions has no percentage (0 %,
 * shown as unavailable by the pages). Progress over time: the size of the
 * whole bank right now. The schema stores no question creation dates, so
 * historical points cannot know how big the bank was back then — adding
 * questions can lower an old point's percentage. That tradeoff is documented
 * in the API specification rather than papered over with invented history.
 *
 * <h2>Time zone</h2>
 * Days are calendar days in the server's default time zone, the same zone the
 * stored {@code answered_at} values are read in; a day's value is the state at
 * the last instant of that day.
 */
@Service
public class StatisticsService {

    private final AttemptQuestionRepository attemptQuestionRepository;
    private final QuestionRepository questionRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;

    public StatisticsService(
            AttemptQuestionRepository attemptQuestionRepository,
            QuestionRepository questionRepository,
            SubjectRepository subjectRepository,
            UserRepository userRepository
    ) {
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.questionRepository = questionRepository;
        this.subjectRepository = subjectRepository;
        this.userRepository = userRepository;
    }

    /**
     * The logged-in student's question mastery per subject, for the Statistics
     * page.
     *
     * @param email user's email id
     * @return one row per subject in the bank, ordered by subject id
     */
    public List<SubjectPerformanceResponse> getSubjectPerformance(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        return subjectMasteryFor(user);
    }

    /**
     * Question mastery per subject: mastered questions ÷ questions in the
     * subject, for every subject in the bank.
     * <p>
     * Shared by the Statistics page and the admin's Learner Progress, so a
     * student and a course leader always see the same numbers. Subjects the
     * student has not answered are included with 0 mastered; subjects without
     * questions are included with a total of 0 (no percentage).
     *
     * @param user the student
     * @return one row per subject, ordered by subject id
     */
    public List<SubjectPerformanceResponse> subjectMasteryFor(User user) {
        return toSubjectMastery(
                attemptQuestionRepository.findCountedAnswers(user),
                subjectRepository.findQuestionCounts());
    }

    /**
     * The calculation behind {@link #subjectMasteryFor}: no database, so a
     * test can call it directly with answers it made up.
     *
     * @param answers  the student's counted answers, oldest first
     * @param subjects every subject with its number of questions
     * @return one row per subject, in the order of {@code subjects}
     */
    static List<SubjectPerformanceResponse> toSubjectMastery(
            List<CountedAnswer> answers,
            List<SubjectQuestionCount> subjects
    ) {
        // One entry per answered question: its latest answer. A question's
        // subject comes from the answer, so unanswered questions never count.
        Collection<CountedAnswer> latest = latestAnswerPerQuestion(answers).values();

        Map<Long, Long> masteredBySubject = latest.stream()
                .filter(CountedAnswer::isCorrect)
                .collect(Collectors.groupingBy(CountedAnswer::subjectId, Collectors.counting()));

        // Questions answered at least once, not answers: a question answered
        // three times counts once.
        Map<Long, Long> answeredBySubject = latest.stream()
                .collect(Collectors.groupingBy(CountedAnswer::subjectId, Collectors.counting()));

        return subjects.stream()
                .map(subject -> {
                    long total = subject.questionCount();
                    long mastered = masteredBySubject.getOrDefault(subject.subjectId(), 0L);
                    long answered = answeredBySubject.getOrDefault(subject.subjectId(), 0L);

                    return new SubjectPerformanceResponse(
                            subject.subjectId(),
                            subject.subjectName(),
                            mastered,
                            total,
                            answered,
                            percentage(mastered, total)
                    );
                })
                .toList();
    }

    /**
     * Above this many weeks the chart gets one point per week instead of one
     * per day, so a long range stays readable.
     */
    static final int MAX_WEEKS_WITH_DAILY_POINTS = 4;

    /**
     * The share of the whole question bank the student had mastered over the
     * last {@code weeks} weeks, oldest first: one point per calendar day for
     * up to {@link #MAX_WEEKS_WITH_DAILY_POINTS} weeks, otherwise one point
     * per week (its last day).
     *
     * @param email user's email
     * @param weeks number of calendar weeks (Monday–Sunday) to show, the
     *              current week included
     * @return the points, oldest first; empty when the student has answered
     *         nothing or the bank is empty
     */
    public List<ProgressOverTimeResponse> getProgressOverTime(String email, int weeks) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));

        LocalDate today = LocalDate.now();
        // Exactly `weeks` calendar weeks, the current one included.
        LocalDate from = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .minusWeeks(weeks - 1);

        List<ProgressOverTimeResponse> days = masteryPerDay(
                attemptQuestionRepository.findCountedAnswers(user),
                questionRepository.count(),
                from,
                today);

        return weeks > MAX_WEEKS_WITH_DAILY_POINTS ? lastDayPerWeek(days) : days;
    }

    /**
     * Mastery at the end of every calendar day from {@code from} to {@code to}.
     * <p>
     * The answers are replayed in time order with a running count, so a day's
     * value is the state <em>at that day</em> and not today's state
     * back-dated: question A right → wrong → right gives 1 → 0 → 1. Answers
     * given before {@code from} decide the first day's state. Days without
     * answers keep the previous day's value and have {@code practised} false.
     *
     * @param answers the student's counted answers, oldest first
     * @param total   questions in the bank now
     * @param from    first day (inclusive)
     * @param to      last day (inclusive)
     * @return one point per day, oldest first; empty when there are no
     *         answers or no questions
     */
    static List<ProgressOverTimeResponse> masteryPerDay(
            List<CountedAnswer> answers,
            long total,
            LocalDate from,
            LocalDate to
    ) {
        if (answers.isEmpty() || total == 0) {
            // Nothing to show, and no division by zero.
            return List.of();
        }

        // Each answered question's latest result: true = mastered.
        Map<Long, Boolean> latestCorrect = new HashMap<>();
        long mastered = 0;
        int next = 0;

        List<ProgressOverTimeResponse> points = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            boolean practised = false;

            // Every answer up to and including this day, in the order given.
            while (next < answers.size()
                    && !answers.get(next).answeredAt().toLocalDate().isAfter(day)) {
                CountedAnswer answer = answers.get(next++);
                boolean wasMastered = Boolean.TRUE.equals(
                        latestCorrect.put(answer.questionId(), answer.isCorrect()));

                // The count only changes when a question flips.
                if (answer.isCorrect() && !wasMastered) {
                    mastered++;
                } else if (!answer.isCorrect() && wasMastered) {
                    mastered--;
                }
                practised |= answer.answeredAt().toLocalDate().equals(day);
            }

            points.add(new ProgressOverTimeResponse(
                    day, percentage(mastered, total), mastered, total, practised));
        }
        return points;
    }

    /**
     * One point per week (Monday–Sunday): the week's last day in
     * {@code days}, practised if any day of that week was. The current week's
     * point is today.
     *
     * @param days one point per day, oldest first
     * @return one point per week, oldest first
     */
    static List<ProgressOverTimeResponse> lastDayPerWeek(List<ProgressOverTimeResponse> days) {
        Map<LocalDate, ProgressOverTimeResponse> byWeek = new LinkedHashMap<>();
        for (ProgressOverTimeResponse day : days) {
            LocalDate monday = day.date().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            ProgressOverTimeResponse earlier = byWeek.get(monday);
            boolean practised = day.practised() || (earlier != null && earlier.practised());

            // A later day of the same week replaces the earlier one.
            byWeek.put(monday, new ProgressOverTimeResponse(
                    day.date(),
                    day.percentage(),
                    day.mastered(),
                    day.total(),
                    practised));
        }
        return List.copyOf(byWeek.values());
    }

    /**
     * The last answer of each question, keeping the repository's order, so
     * equal timestamps resolve by the persisted answer id.
     */
    static Map<Long, CountedAnswer> latestAnswerPerQuestion(List<CountedAnswer> answers) {
        Map<Long, CountedAnswer> latest = new LinkedHashMap<>();
        for (CountedAnswer answer : answers) {
            latest.put(answer.questionId(), answer);
        }
        return latest;
    }

    /** Rounded percentage; 0 when there is nothing to divide by. */
    private static long percentage(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 100.0 / whole);
    }
}
