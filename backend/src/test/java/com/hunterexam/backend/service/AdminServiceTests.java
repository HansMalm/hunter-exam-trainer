package com.hunterexam.backend.service;

import com.hunterexam.backend.domain.ExamRules;
import com.hunterexam.backend.dto.AdminStatsResponse;
import com.hunterexam.backend.dto.LearnerProgressResponse;
import com.hunterexam.backend.dto.LearnerSummaryResponse;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTests {

    @Mock UserRepository userRepository;
    @Mock AttemptQuestionRepository attemptQuestionRepository;
    @Mock QuestionRepository questionRepository;
    @Mock SubjectRepository subjectRepository;
    @Mock FeedbackRepository feedbackRepository;
    @Mock StatisticsService statisticsService;

    private AdminService adminService;
    private User learner;

    @BeforeEach
    void setUp() {
        adminService = new AdminService(userRepository, attemptQuestionRepository,
                questionRepository, subjectRepository,
                feedbackRepository, statisticsService, new ExamRules(70, 60, 60));
        learner = new User();
        learner.setId(1L);
        learner.setFullName("Test Learner");
        learner.setEmail("learner@test.com");
        learner.setRole(Role.STUDENT);
        learner.setCreatedAt(LocalDateTime.now().minusDays(30));
        // These tests are about aggregation, so the learner shares everything;
        // the private-by-default behaviour and the filtering itself are
        // covered by the tests at the bottom of this class and by
        // StudentResultSharingIntegrationTests.
        learner.setShareSubjectStatistics(true);
        learner.setShareMockExamResults(true);
    }

    /** One scored mock exam of the learner, as the grouped query returns it. */
    private MockExamScore exam(long correct, long total, LocalDateTime at) {
        return new MockExamScore(100L, learner.getId(), at, null, total, correct);
    }

    /** One subject's question-mastery row, as the shared calculation returns it. */
    private SubjectPerformanceResponse mastery(long subjectId, String name,
                                               long mastered, long total) {
        return new SubjectPerformanceResponse(subjectId, name, mastered, total,
                mastered, mastered * 100 / Math.max(total, 1));
    }

    /** The learner's latest counted answer, as the grouped query returns it. */
    private List<LastAnswer> lastAnswer(LocalDateTime at) {
        return List.of(new LastAnswer(learner.getId(), at));
    }

    private User user(long id, String fullName, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(fullName);
        u.setRole(role);
        return u;
    }

    @Test
    void learnerWithNoResultsShowsEmptyState() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);
        assertEquals(0, lr.mockExams().count());
        assertNull(lr.mockExams().latestScore());
        assertNull(lr.mockExams().bestScore());
        assertNull(lr.mockExams().latestPassed());
        assertNull(lr.lastActivityAt());
        assertTrue(lr.subjectPerformances().isEmpty());
    }

    @Test
    void learnerWithOnlyMockExamsShowsExamsAndLastActivity() {
        LocalDateTime examTime = LocalDateTime.now().minusDays(2);
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(attemptQuestionRepository.findScoredMockExams(List.of(learner)))
                .thenReturn(List.of(
                        exam(62, 70, examTime),
                        exam(55, 70, examTime.minusDays(5))
                ));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertEquals(2, lr.mockExams().count());
        assertEquals(89, lr.mockExams().latestScore());
        assertEquals(89, lr.mockExams().bestScore());
        assertEquals(examTime, lr.mockExams().latestAt());
        assertTrue(lr.mockExams().latestPassed());
        assertEquals(examTime, lr.lastActivityAt());
        assertTrue(lr.subjectPerformances().isEmpty());
    }

    @Test
    void learnerWithOnlyPracticeShowsPracticeAndLastActivity() {
        LocalDateTime practiceTime = LocalDateTime.now().minusDays(1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(attemptQuestionRepository.findLastCountedAnswers(List.of(learner)))
                .thenReturn(lastAnswer(practiceTime));
        when(statisticsService.subjectMasteryFor(learner))
                .thenReturn(List.of(mastery(3L, "Ekologi", 8, 10)));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertEquals(0, lr.mockExams().count());
        assertNull(lr.mockExams().latestScore());
        assertEquals(practiceTime, lr.lastActivityAt());
        assertEquals(1, lr.subjectPerformances().size());
        assertEquals("Ekologi", lr.subjectPerformances().getFirst().getSubjectName());
        assertEquals(80, lr.subjectPerformances().getFirst().getPercentage());
        assertEquals(8, lr.subjectPerformances().getFirst().getMastered());
        assertEquals(10, lr.subjectPerformances().getFirst().getTotal());
    }

    @Test
    void learnerWithBothShowsLatestActivity() {
        LocalDateTime practiceTime = LocalDateTime.now().minusDays(5);
        LocalDateTime examTime = LocalDateTime.now().minusDays(1);  // more recent
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(attemptQuestionRepository.findScoredMockExams(List.of(learner)))
                .thenReturn(List.of(exam(62, 70, examTime)));
        when(attemptQuestionRepository.findLastCountedAnswers(List.of(learner)))
                .thenReturn(lastAnswer(practiceTime));
        when(statisticsService.subjectMasteryFor(learner))
                .thenReturn(List.of(mastery(3L, "Ekologi", 7, 10)));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertEquals(1, lr.mockExams().count());
        assertEquals(89, lr.mockExams().latestScore());
        assertEquals(examTime, lr.lastActivityAt());  // should pick the newer exam, not practice
        assertEquals(1, lr.subjectPerformances().size());
    }

    @Test
    void latestExamBelowPassThresholdFails() {
        LocalDateTime examTime = LocalDateTime.now();
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(attemptQuestionRepository.findScoredMockExams(List.of(learner)))
                .thenReturn(List.of(exam(59, 70, examTime)));  // 59/70 = 84%

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertFalse(lr.mockExams().latestPassed());
    }

    @Test
    void subjectsAreSortedWeakestFirstWithQuestionlessSubjectsLast() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(statisticsService.subjectMasteryFor(learner)).thenReturn(List.of(
                mastery(3L, "Ekologi", 18, 20),    // 90 %
                mastery(4L, "Vapen", 4, 10),       // 40 %
                mastery(5L, "Ny", 0, 0)));         // nothing to master yet

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        // Weakest mastery first, and a subject without questions comes last —
        // it cannot be "weakest" when there is nothing to master.
        assertEquals("Vapen", lr.subjectPerformances().get(0).getSubjectName());
        assertEquals(40, lr.subjectPerformances().get(0).getPercentage());
        assertEquals(90, lr.subjectPerformances().get(1).getPercentage());
        assertEquals("Ny", lr.subjectPerformances().get(2).getSubjectName());
        assertEquals(0, lr.subjectPerformances().get(2).getTotal());
    }

    @Test
    void latestAndBestMockExamCanDiffer() {
        // The query returns exams newest first
        LocalDateTime now = LocalDateTime.now();
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(attemptQuestionRepository.findScoredMockExams(List.of(learner))).thenReturn(List.of(
                exam(50, 70, now.minusDays(1)),    // latest: 71 %
                exam(63, 70, now.minusDays(3))));  // best: 90 %

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertEquals(2, lr.mockExams().count());
        assertEquals(71, lr.mockExams().latestScore());
        assertEquals(90, lr.mockExams().bestScore());
        assertFalse(lr.mockExams().latestPassed());   // 50 of 70
    }

    // ----- Sharing choices: hidden results never reach the response -----

    @Test
    void hiddenSubjectStatisticsAreNotReturnedNorQueried() {
        learner.setShareSubjectStatistics(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertNull(lr.subjectPerformances());
        // Not even an empty stand-in that could be read as "no answers", and
        // the mastery calculation itself is never run for a hidden category.
        verify(attemptQuestionRepository, never()).findLastCountedAnswers(any());
        verify(statisticsService, never()).subjectMasteryFor(any());
    }

    @Test
    void hiddenMockExamsAreNotReturnedNorQueried() {
        learner.setShareMockExamResults(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertNull(lr.mockExams());
        verify(attemptQuestionRepository, never()).findScoredMockExams(any());
    }

    @Test
    void partiallySharedProgressShowsOnlyTheSharedCategory() {
        learner.setShareMockExamResults(false);
        LocalDateTime practiceTime = LocalDateTime.now().minusDays(1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));
        when(attemptQuestionRepository.findLastCountedAnswers(List.of(learner)))
                .thenReturn(lastAnswer(practiceTime));
        when(statisticsService.subjectMasteryFor(learner))
                .thenReturn(List.of(mastery(3L, "Ekologi", 8, 10)));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertEquals(1, lr.subjectPerformances().size());
        assertEquals(80, lr.subjectPerformances().getFirst().getPercentage());
        assertNull(lr.mockExams());
        assertEquals(practiceTime, lr.lastActivityAt());   // only from the shared category
        verify(attemptQuestionRepository, never()).findScoredMockExams(any());
    }

    @Test
    void nothingSharedMeansNoResultsAndNoLastActivity() {
        learner.setShareSubjectStatistics(false);
        learner.setShareMockExamResults(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(learner));

        LearnerProgressResponse lr = adminService.getLearnerProgress(1L);

        assertNull(lr.subjectPerformances());
        assertNull(lr.mockExams());
        assertNull(lr.lastActivityAt());
        verifyNoInteractions(attemptQuestionRepository);
        verify(statisticsService, never()).subjectMasteryFor(any());
    }

    @Test
    void newAccountsArePrivateByDefault() {
        User fresh = new User();

        assertFalse(fresh.isShareSubjectStatistics());
        assertFalse(fresh.isShareMockExamResults());
    }

    @Test
    void unknownUserIdThrowsNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> adminService.getLearnerProgress(99L));
    }

    @Test
    void learnersListShowsAdminsFirstThenStudentsByName() {
        User admin = user(5L, "Zara Admin", Role.ADMIN);
        User bertil = user(2L, "bertil Student", Role.STUDENT);   // lower case: sorting ignores case
        when(userRepository.findAll()).thenReturn(List.of(learner, admin, bertil));

        List<LearnerSummaryResponse> result = adminService.getLearners();

        assertEquals(List.of(
                new LearnerSummaryResponse(5L, "Zara Admin", Role.ADMIN),
                new LearnerSummaryResponse(2L, "bertil Student", Role.STUDENT),
                new LearnerSummaryResponse(1L, "Test Learner", Role.STUDENT)
        ), result);
    }

    @Test
    void learnersListIsEmptyWithNoUsers() {
        when(userRepository.findAll()).thenReturn(List.of());

        assertTrue(adminService.getLearners().isEmpty());
    }

    @Test
    void statsCountQuestionsSubjectsAndEveryStudent() {
        when(questionRepository.count()).thenReturn(42L);
        when(subjectRepository.count()).thenReturn(5L);
        when(userRepository.countByRole(Role.STUDENT)).thenReturn(17L);
        when(feedbackRepository.countByHandledFalse()).thenReturn(3L);

        AdminStatsResponse stats = adminService.getStats();

        assertEquals(42L, stats.questionCount());
        assertEquals(5L, stats.subjectCount());
        assertEquals(17L, stats.studentCount());
        assertEquals(3L, stats.unhandledFeedbackCount());
        // Students are counted by role alone, so inactive accounts stay included.
        verify(userRepository).countByRole(Role.STUDENT);
    }

    @Test
    void statsAreZeroWhenTheRepositoriesAreEmpty() {
        when(questionRepository.count()).thenReturn(0L);
        when(subjectRepository.count()).thenReturn(0L);
        when(userRepository.countByRole(Role.STUDENT)).thenReturn(0L);

        AdminStatsResponse stats = adminService.getStats();

        assertEquals(0L, stats.questionCount());
        assertEquals(0L, stats.subjectCount());
        assertEquals(0L, stats.studentCount());
        assertEquals(0L, stats.unhandledFeedbackCount());
    }
}