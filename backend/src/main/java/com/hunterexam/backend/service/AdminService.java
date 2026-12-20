package com.hunterexam.backend.service;

import com.hunterexam.backend.domain.ExamRules;
import com.hunterexam.backend.dto.AdminStatsResponse;
import com.hunterexam.backend.dto.LearnerProgressResponse;
import com.hunterexam.backend.dto.LearnerSummaryResponse;
import com.hunterexam.backend.dto.MockExamSummary;
import com.hunterexam.backend.dto.SubjectPerformanceResponse;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.FeedbackRepository;
import com.hunterexam.backend.repository.QuestionRepository;
import com.hunterexam.backend.repository.SubjectRepository;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.repository.projection.LastAnswer;
import com.hunterexam.backend.repository.projection.MockExamScore;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final QuestionRepository questionRepository;
    private final SubjectRepository subjectRepository;
    private final FeedbackRepository feedbackRepository;
    private final StatisticsService statisticsService;
    private final ExamRules examRules;

    public AdminService(
            UserRepository userRepository,
            AttemptQuestionRepository attemptQuestionRepository,
            QuestionRepository questionRepository,
            SubjectRepository subjectRepository,
            FeedbackRepository feedbackRepository,
            StatisticsService statisticsService,
            ExamRules examRules
    ) {
        this.userRepository = userRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.questionRepository = questionRepository;
        this.subjectRepository = subjectRepository;
        this.feedbackRepository = feedbackRepository;
        this.statisticsService = statisticsService;
        this.examRules = examRules;
    }

    /**
     * Counts for the overview cards. Students are counted by role only, so
     * accounts that cannot use password login are included.
     */
    public AdminStatsResponse getStats() {
        return new AdminStatsResponse(
                questionRepository.count(),
                subjectRepository.count(),
                userRepository.countByRole(Role.STUDENT),
                feedbackRepository.countByHandledFalse()
        );
    }

    /**
     * Every user for the admin's list: admins first, then students, each group by name.
     */
    public List<LearnerSummaryResponse> getLearners() {
        return userRepository.findAll().stream()
                .sorted(Comparator
                        .comparingInt((User user) -> user.getRole() == Role.ADMIN ? 0 : 1)
                        .thenComparing(User::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(user -> new LearnerSummaryResponse(
                        user.getId(), user.getFullName(), user.getRole()))
                .toList();
    }

    /**
     * Progress for one user (student or admin), for the admin's detail view.
     * <p>
     * Respects the student's sharing choices: a category the student
     * has not shared is {@code null} in the response and is never even read
     * from the database, so hidden results cannot leak through the response,
     * its totals or its timestamps. Students always see their own results
     * through their own endpoints — only these admin reads are filtered.
     *
     * @throws NotFoundException if no user has this id
     */
    public LearnerProgressResponse getLearnerProgress(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        boolean shareSubjectStatistics = user.isShareSubjectStatistics();
        boolean shareMockExamResults = user.isShareMockExamResults();

        // The repository queries take a list of users; here it's a list of one.
        // Hidden categories are not queried at all: the mastery calculation
        // and the answer totals are both behind the sharing flag.
        List<User> oneUser = List.of(user);
        List<LastAnswer> lastAnswers = shareSubjectStatistics
                ? attemptQuestionRepository.findLastCountedAnswers(oneUser)
                : List.of();
        List<SubjectPerformanceResponse> subjectMastery = shareSubjectStatistics
                ? statisticsService.subjectMasteryFor(user)
                : null;
        List<MockExamScore> examScores = shareMockExamResults
                ? attemptQuestionRepository.findScoredMockExams(oneUser)
                : List.of();

        return buildLearnerProgress(
                user,
                subjectMastery,
                lastAnswers,
                examScores,
                shareMockExamResults);
    }

    private LearnerProgressResponse buildLearnerProgress(
            User learner,
            List<SubjectPerformanceResponse> subjectMastery,
            List<LastAnswer> lastAnswers,
            List<MockExamScore> examScores,
            boolean shareMockExamResults
    ) {

        // null means "not shared by this student" — deliberately different
        // from an empty list or MockExamSummary.empty(), which mean "shared,
        // but there is no data yet", so hidden results are never shown as
        // zero performance.
        // Same numbers as the student's own Statistics page, weakest mastery
        // first; subjects without questions come last (nothing to master yet).
        List<SubjectPerformanceResponse> perSubject = subjectMastery == null
                ? null
                : subjectMastery.stream()
                        .sorted(Comparator
                                .comparingLong((SubjectPerformanceResponse row) ->
                                        row.getTotal() == 0 ? 1 : 0)
                                .thenComparingLong(SubjectPerformanceResponse::getPercentage))
                        .toList();
        MockExamSummary mockExams = shareMockExamResults
                ? aggregateMockExams(examScores)
                : null;

        // Last activity is derived from the same answers, so it is only
        // computed from categories the student actually shares; with nothing
        // shared there is no activity to report.
        LocalDateTime lastActivity = computeLastActivity(lastAnswers, examScores);

        return new LearnerProgressResponse(
                learner.getId(),
                learner.getFullName(),
                learner.getEmail(),
                learner.getRole(),
                learner.getCreatedAt(),
                lastActivity,
                perSubject,
                mockExams
        );
    }

    /**
     * Count, latest, best and pass/fail from the student's scored mock exams.
     *
     * @param examScores scored mock exams, newest first (as the query returns them)
     */
    private MockExamSummary aggregateMockExams(List<MockExamScore> examScores) {

        if (examScores.isEmpty()) {
            return MockExamSummary.empty();
        }

        MockExamScore latest = examScores.getFirst();

        long bestScore = examScores.stream()
                .mapToLong(MockExamScore::score)
                .max()
                .orElse(0);

        boolean latestPassed = examRules.isPassed(latest.correct(), latest.total());

        return new MockExamSummary(
                examScores.size(),
                (int) latest.score(),
                latest.finishedAt(),
                (int) bestScore,
                latestPassed
        );
    }

    /**
     * The student's latest counted answer (practice or mock exam) or latest
     * mock exam submit, whichever is newest. An exam's answers are given
     * before it is submitted, so its {@code finishedAt} is usually the later
     * one. Callers pass only the categories the student shares, so hidden
     * activity never shows up here.
     *
     * @return null when the given categories have no answers and no exams
     */
    private LocalDateTime computeLastActivity(
            List<LastAnswer> lastAnswers,
            List<MockExamScore> examScores
    ) {
        Stream<LocalDateTime> answerTimes = lastAnswers.stream()
                .map(LastAnswer::answeredAt);
        Stream<LocalDateTime> examTimes = examScores.stream()
                .map(MockExamScore::finishedAt);

        return Stream.concat(answerTimes, examTimes)
                .filter(t -> t != null)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }
}
