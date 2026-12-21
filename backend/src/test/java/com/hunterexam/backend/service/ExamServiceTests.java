package com.hunterexam.backend.service;

import com.hunterexam.backend.domain.ExamRules;
import com.hunterexam.backend.dto.ExamSubmitResponse;
import com.hunterexam.backend.dto.ExamStartResponse;
import com.hunterexam.backend.dto.ExamSubmitRequest;
import com.hunterexam.backend.entity.Attempt;
import com.hunterexam.backend.entity.AttemptQuestion;
import com.hunterexam.backend.entity.AttemptType;
import com.hunterexam.backend.entity.Question;
import com.hunterexam.backend.entity.Subject;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.ConflictException;
import com.hunterexam.backend.exception.ExamAlreadyEndedException;
import com.hunterexam.backend.exception.ExamTimeLimitExceededException;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.AttemptRepository;
import com.hunterexam.backend.repository.QuestionRepository;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ExamService}.
 * <p>
 * The repositories are Mockito mocks, so no database is used.
 */
@ExtendWith(MockitoExtension.class)
class ExamServiceTests {

    private static final Long ATTEMPT_ID = 1L;
    private static final String EMAIL = "student@example.test";

    @Mock QuestionRepository questionRepository;
    @Mock UserRepository userRepository;
    @Mock AttemptRepository attemptRepository;
    @Mock AttemptQuestionRepository attemptQuestionRepository;

    private final ExamRules examRules = new ExamRules(70, 60, 60);
    private ExamService examService;
    private User user;
    private Subject subject;

    @BeforeEach
    void setUp() {
        examService = new ExamService(questionRepository,
            userRepository, attemptRepository, attemptQuestionRepository, examRules);
        user = new User();
        user.setEmail(EMAIL);
        ReflectionTestUtils.setField(user, "id", 1L);

        // Ownership checks in submitExam and startExam need the user lookup.
        // lenient() so tests that never reach the lookup don't fail strictness checks.
        lenient().when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        subject = new Subject();
        subject.setId(7L);

        // Ending an exam goes through the atomic "close only if still open"
        // update; 1 = this call was the one that closed it (the mock default
        // 0 would mean "already closed elsewhere").
        lenient().when(attemptRepository.finishIfOpen(anyLong(), any())).thenReturn(1);
    }

    /** A question whose correct answer is option B ("Two"). */
    private Question question(long id) {
        Question question = new Question();
        question.setId(id);
        question.setOptionA("One");
        question.setOptionB("Two");
        question.setOptionC("Three");
        question.setOptionD("Four");
        question.setCorrectAnswer("B");
        question.setSubject(subject);
        return question;
    }

    /** Fakes a running exam with the given answers already saved on its rows. */
    private Attempt givenOpenExamWith(List<Question> questions, Map<Long, String> answers) {
        return givenOpenExamWith(questions, answers, LocalDateTime.now());
    }

    /** Overload: the exam started at the given time. */
    private Attempt givenOpenExamWith(
        List<Question> questions,
        Map<Long, String> answers,
        LocalDateTime startedAt
    ) {
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM, startedAt);
        List<AttemptQuestion> rows = new ArrayList<>();
        for (int position = 0; position < questions.size(); position++) {
            Question question = questions.get(position);
            AttemptQuestion row = new AttemptQuestion(exam, question, position);
            String answer = answers.get(question.getId());
            if (answer != null) {
                row.recordAnswer(answer, answer.equals(question.getCorrectAnswer()), startedAt);
            }
            rows.add(row);
        }
        when(attemptQuestionRepository.findByAttemptIdOrderByPosition(ATTEMPT_ID)).thenReturn(rows);
        return exam;
    }

    /** A modifiable list of `count` questions with ids 1..count. */
    private List<Question> questionBank(int count) {
        List<Question> bank = new ArrayList<>();
        for (long id = 1; id <= count; id++) {
            bank.add(question(id));
        }
        return bank;
    }

    private ExamSubmitRequest submission() {
        ExamSubmitRequest request = new ExamSubmitRequest();
        request.setAttemptId(ATTEMPT_ID);
        return request;
    }

    // ----- saveAnswer -----

    /** Fakes a stored attempt of the given type, owned by the user, started now. */
    private Attempt givenAttempt(AttemptType type) {
        return givenAttempt(type, LocalDateTime.now());
    }

    /**
     * Overload: the attempt started at the given time. A mock exam gets the
     * deadline that starting it saves (60-minute limit + 2 minutes grace).
     */
    private Attempt givenAttempt(AttemptType type, LocalDateTime startedAt) {
        Attempt attempt = new Attempt(user, type, startedAt);
        if (type == AttemptType.MOCK_EXAM) {
            attempt.setAnswerDeadline(startedAt.plusMinutes(62));
        }
        ReflectionTestUtils.setField(attempt, "id", ATTEMPT_ID);
        when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.of(attempt));
        return attempt;
    }

    /** Fakes the attempt's row for the given question (correct answer B). */
    private AttemptQuestion givenRow(Attempt attempt, long questionId) {
        AttemptQuestion row = new AttemptQuestion(attempt, question(questionId), 0);
        when(attemptQuestionRepository.findByAttemptIdAndQuestionId(ATTEMPT_ID, questionId))
            .thenReturn(Optional.of(row));
        return row;
    }

    @Test
    void saveAnswerStoresTheAnswerOnTheQuestionsRow() {
        AttemptQuestion row = givenRow(givenAttempt(AttemptType.MOCK_EXAM), 1L);

        examService.saveAnswer(ATTEMPT_ID, 1L, "B", EMAIL);

        assertTrue(row.isAnswered());
        assertEquals("B", row.getChosenOption());
        assertTrue(row.getCorrect());
        verify(attemptQuestionRepository).save(row);
    }

    @Test
    void saveAnswerCanChangeAnEarlierAnswer() {
        AttemptQuestion row = givenRow(givenAttempt(AttemptType.MOCK_EXAM), 1L);

        examService.saveAnswer(ATTEMPT_ID, 1L, "B", EMAIL);
        examService.saveAnswer(ATTEMPT_ID, 1L, "C", EMAIL);

        assertEquals("C", row.getChosenOption());
        assertFalse(row.getCorrect());
    }

    @Test
    void saveAnswerRejectsAPracticeRound() {
        // Practice answers may only be given once; this endpoint must not change them.
        givenAttempt(AttemptType.SUBJECT_PRACTICE);

        assertThrows(NotFoundException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 1L, "B", EMAIL));
    }

    @Test
    void saveAnswerRejectsUnknownExam() {
        when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 1L, "B", EMAIL));
    }

    // ----- Security: ownership -----

    @Test
    void saveAnswerRejectsOtherUser() {
        givenAttempt(AttemptType.MOCK_EXAM);

        // A different user is logged in
        User otherUser = new User();
        otherUser.setEmail("other@example.test");
        ReflectionTestUtils.setField(otherUser, "id", 99L);
        when(userRepository.findByEmail("other@example.test")).thenReturn(Optional.of(otherUser));

        assertThrows(AccessDeniedException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 1L, "B", "other@example.test"));
    }

    // ----- saveAnswer: only a running exam, only its own questions -----

    @Test
    void saveAnswerRejectsSubmittedExam() {
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM);
        ReflectionTestUtils.setField(exam, "finishedAt", LocalDateTime.now());

        assertThrows(ConflictException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 1L, "B", EMAIL));
    }

    @Test
    void saveAnswerRejectsQuestionNotInTheExam() {
        givenAttempt(AttemptType.MOCK_EXAM);
        when(attemptQuestionRepository.findByAttemptIdAndQuestionId(ATTEMPT_ID, 999L))
            .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 999L, "B", EMAIL));
    }

    // ----- submitExam: uses server-saved answers -----

    @Test
    void submitUsesServerSavedAnswers() {
        givenOpenExamWith(
            List.of(question(1), question(2), question(3), question(4)),
            Map.of(1L, "B", 2L, "B", 3L, "B", 4L, "B")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(4, result.getTotalQuestions());
        assertEquals(4, result.getCorrectAnswers());
        assertEquals(100, result.getScore());
    }

    // ----- Scoring -----

    @Test
    void allCorrectAnswersGiveFullScore() {
        givenOpenExamWith(
            List.of(question(1), question(2), question(3), question(4)),
            Map.of(1L, "B", 2L, "B", 3L, "B", 4L, "B")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(4, result.getTotalQuestions());
        assertEquals(4, result.getCorrectAnswers());
        assertEquals(0, result.getIncorrectAnswers());
        assertEquals(0, result.getUnanswered());
        assertEquals(100, result.getScore());
    }

    @Test
    void mixedAnswersAreCountedAsCorrectIncorrectAndUnanswered() {
        // Q1 right, Q2 wrong, Q3 skipped, Q4 right
        givenOpenExamWith(
            List.of(question(1), question(2), question(3), question(4)),
            Map.of(1L, "B", 2L, "A", 4L, "B")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(4, result.getTotalQuestions());
        assertEquals(2, result.getCorrectAnswers());
        assertEquals(1, result.getIncorrectAnswers());
        assertEquals(1, result.getUnanswered());
        assertEquals(50, result.getScore());
    }

    @Test
    void scoreIsRoundedToNearestWholePercent() {
        // 2 of 3 right = 66.67%
        givenOpenExamWith(
            List.of(question(1), question(2), question(3)),
            Map.of(1L, "B", 2L, "B", 3L, "A")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(67, result.getScore());
    }

    @Test
    void resultCountsRightWrongAndSkippedQuestions() {
        // 4 questions: 2 right, 1 wrong, 1 skipped
        givenOpenExamWith(
            List.of(question(1), question(2), question(3), question(4)),
            Map.of(1L, "B", 2L, "A", 4L, "B")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(4, result.getTotalQuestions());
        assertEquals(2, result.getCorrectAnswers());
        assertEquals(1, result.getIncorrectAnswers());
        assertEquals(1, result.getUnanswered());
        assertEquals(50, result.getScore());
    }

    @Test
    void scoresAllIssuedQuestionsNotOnlyTheAnsweredOnes() {
        // Server issued 3 questions, only 1 answer saved
        givenOpenExamWith(
            List.of(question(1), question(2), question(3)),
            Map.of(1L, "B")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(3, result.getTotalQuestions());
        assertEquals(1, result.getCorrectAnswers());
        assertEquals(2, result.getUnanswered());
    }

    // ----- submitExam: closes the exam and adds to the subject totals -----

    @Test
    void submitClosesTheExam() {
        Attempt exam = givenOpenExamWith(List.of(question(1)), Map.of(1L, "B"));

        examService.submitExam(submission(), EMAIL);

        assertTrue(exam.isFinished());
        assertTrue(exam.isScored(), "an exam submitted in time counts as scored");
        // Closing goes through the atomic "only if still open" update.
        verify(attemptRepository).finishIfOpen(eq(ATTEMPT_ID), any());
    }

    @Test
    void submittedExamCannotBeAnsweredAfterwards() {
        Attempt exam = givenOpenExamWith(List.of(question(1)), Map.of(1L, "B"));
        examService.submitExam(submission(), EMAIL);
        assertTrue(exam.isFinished());

        assertThrows(ConflictException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 1L, "A", EMAIL));
    }

    @Test
    void practiceRoundCannotBeSubmittedAsAnExam() {
        givenAttempt(AttemptType.SUBJECT_PRACTICE);

        assertThrows(NotFoundException.class,
            () -> examService.submitExam(submission(), EMAIL));

        verify(attemptRepository, never()).finishIfOpen(anyLong(), any());
    }

    // ----- Security: ownership -----

    @Test
    void otherUserCannotSubmitSomeonesExam() {
        givenAttempt(AttemptType.MOCK_EXAM);

        User otherUser = new User();
        otherUser.setEmail("other@example.test");
        ReflectionTestUtils.setField(otherUser, "id", 99L);
        when(userRepository.findByEmail("other@example.test")).thenReturn(Optional.of(otherUser));

        assertThrows(AccessDeniedException.class,
            () -> examService.submitExam(submission(), "other@example.test"));

        verifyNoInteractions(attemptQuestionRepository);
    }

    @Test
    void startExamCreatesMockExamAttemptWith70QuestionsInOrder() {
        when(questionRepository.findAll()).thenReturn(questionBank(100));
        givenAttemptIsSavedWithId(42L);

        ExamStartResponse response = examService.startExam(EMAIL);

        ArgumentCaptor<Attempt> attempt = ArgumentCaptor.forClass(Attempt.class);
        verify(attemptRepository).save(attempt.capture());
        assertSame(user, attempt.getValue().getUser());
        assertEquals(AttemptType.MOCK_EXAM, attempt.getValue().getType());
        assertFalse(attempt.getValue().isFinished());
        // The deadline is saved: start + 60-minute limit + 2 minutes grace
        assertEquals(attempt.getValue().getStartedAt().plusMinutes(62),
                attempt.getValue().getAnswerDeadline());
        assertEquals(60, response.getTimeLimitMinutes());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AttemptQuestion>> rows = ArgumentCaptor.forClass(List.class);
        verify(attemptQuestionRepository).saveAll(rows.capture());
        assertEquals(70, rows.getValue().size());
        for (int i = 0; i < 70; i++) {
            AttemptQuestion row = rows.getValue().get(i);
            assertSame(attempt.getValue(), row.getAttempt());
            assertEquals(i, row.getPosition());
            assertFalse(row.isAnswered());
            // The page shows the questions in the same order as the rows.
            assertEquals(response.getQuestions().get(i).getId(), row.getQuestion().getId());
        }
    }

    /** Fakes saving the attempt: the database would give it an id. */
    private void givenAttemptIsSavedWithId(long id) {
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(call -> {
            Attempt saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", id);
            return saved;
        });
    }

    // ----- Submit rules and time limit -----

    @Test
    void submitWithoutAttemptIdIsRejected() {
        ExamSubmitRequest request = submission();
        request.setAttemptId(null);

        assertThrows(IllegalArgumentException.class,
            () -> examService.submitExam(request, EMAIL));

        verifyNoInteractions(attemptRepository);
    }

    @Test
    void submitWithUnknownAttemptIdIsRejected() {
        when(attemptRepository.findById(ATTEMPT_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
            () -> examService.submitExam(submission(), EMAIL));

        verifyNoInteractions(attemptQuestionRepository);
    }

    @Test
    void examThatIsAlreadySubmittedCannotBeSubmittedAgain() {
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM);
        exam.setFinishedAt(LocalDateTime.now());
        exam.setScored(true);

        // 409 Conflict, with the code for "there is a result".
        ExamAlreadyEndedException failure = assertThrows(ExamAlreadyEndedException.class,
            () -> examService.submitExam(submission(), EMAIL));

        assertEquals(ExamAlreadyEndedException.CODE_SUBMITTED, failure.getCode());
        verifyNoInteractions(attemptQuestionRepository);
    }

    @Test
    void examThatEndedWithoutAResultCannotBeSubmitted() {
        // E.g. closed because the student started a new exam in another tab.
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM);
        exam.setFinishedAt(LocalDateTime.now());

        ExamAlreadyEndedException failure = assertThrows(ExamAlreadyEndedException.class,
            () -> examService.submitExam(submission(), EMAIL));

        assertEquals(ExamAlreadyEndedException.CODE_ENDED, failure.getCode());
    }

    @Test
    void submitMoreThanGracePeriodLateIsRejectedAndClosesTheExamWithoutScore() {
        // 63 minutes elapsed = 60 limit + 2 grace + 1 over.
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM, LocalDateTime.now().minusMinutes(63));

        // Still a 400 (it extends IllegalArgumentException).
        assertThrows(ExamTimeLimitExceededException.class,
            () -> examService.submitExam(submission(), EMAIL));

        assertTrue(exam.isFinished(), "a late exam should be closed");
        assertFalse(exam.isScored(), "a late exam is closed but not scored");
        verify(attemptRepository).finishIfOpen(eq(ATTEMPT_ID), any());
    }

    @Test
    void submitWithinGracePeriodIsAccepted() {
        // 61 minutes elapsed = 60 limit + 2 grace → still accepted
        givenOpenExamWith(
            List.of(question(1)),
            Map.of(1L, "B"),
            LocalDateTime.now().minusMinutes(61)
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(1, result.getCorrectAnswers());
    }

    @Test
    void submitUsesTheDeadlineSavedAtTheStart() {
        // Started 80 minutes ago under a 90-minute limit: its saved deadline
        // is still ahead, whatever the limit is today.
        Attempt exam = givenOpenExamWith(
            List.of(question(1)),
            Map.of(1L, "B"),
            LocalDateTime.now().minusMinutes(80)
        );
        exam.setAnswerDeadline(exam.getStartedAt().plusMinutes(92));

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(1, result.getCorrectAnswers());
    }

    @Test
    void submitOfAnExamWithoutASavedDeadlineUsesTheOldWindow() {
        // An exam started before deadlines were saved: 63 minutes is past 60 + 2
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM, LocalDateTime.now().minusMinutes(63));
        exam.setAnswerDeadline(null);

        assertThrows(ExamTimeLimitExceededException.class,
            () -> examService.submitExam(submission(), EMAIL));
    }

    @Test
    void submitJustBeforeTheTimeLimitIsAccepted() {
        givenOpenExamWith(
            List.of(question(1)),
            Map.of(1L, "B"),
            LocalDateTime.now().minusMinutes(59)
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(1, result.getCorrectAnswers());
    }

    // ----- Starting an exam -----

    @Test
    void startExamWithFewerThan70QuestionsIsRejected() {
        when(questionRepository.findAll()).thenReturn(questionBank(69));

        assertThrows(ConflictException.class, () -> examService.startExam(EMAIL));

        verifyNoInteractions(attemptRepository, attemptQuestionRepository);
    }

    @Test
    void startExamGives70DifferentQuestionsAndTheAttemptId() {
        when(questionRepository.findAll()).thenReturn(questionBank(100));
        givenAttemptIsSavedWithId(42L);

        ExamStartResponse response = examService.startExam(EMAIL);

        assertEquals(42L, response.getAttemptId());
        assertEquals(70, response.getQuestions().size());
        long differentIds = response.getQuestions().stream()
            .map(q -> q.getId())
            .distinct()
            .count();
        assertEquals(70, differentIds, "no question should appear twice");
    }

    // ----- Leaving an exam without scoring it -----

    @Test
    void abandonClosesTheExamWithoutScoringIt() {
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM, LocalDateTime.now().minusMinutes(10));

        examService.abandonExam(ATTEMPT_ID, EMAIL);

        assertTrue(exam.isFinished());
        assertFalse(exam.isScored(), "an abandoned exam must not count as a result");
        verify(attemptRepository).finishIfOpen(eq(ATTEMPT_ID), any());
    }

    @Test
    void anEndingThatLosesTheCloseRaceChangesNothing() {
        // A concurrent ending closed the exam between the read and the close:
        // the conditional close matches no row, so this request must leave
        // the exam as the other request left it.
        when(attemptRepository.finishIfOpen(anyLong(), any())).thenReturn(0);
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM);

        examService.abandonExam(ATTEMPT_ID, EMAIL);

        verify(attemptQuestionRepository, never()).findByAttemptIdOrderByPosition(anyLong());
        assertFalse(exam.isFinished(), "the losing request must not mark the exam itself");
    }

    @Test
    void endingTheSameExamTwiceClosesItOnlyOnce() {
        givenAttempt(AttemptType.MOCK_EXAM);

        examService.abandonExam(ATTEMPT_ID, EMAIL);
        // The retry finds the exam already ended and is rejected (409).
        assertThrows(ConflictException.class,
            () -> examService.abandonExam(ATTEMPT_ID, EMAIL));

        verify(attemptRepository, times(1)).finishIfOpen(eq(ATTEMPT_ID), any());
    }

    @Test
    void abandoningAnAlreadyEndedExamIsAConflict() {
        // Repeated abandonment (double click, two tabs) is rejected, not repeated.
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM);
        exam.setFinishedAt(LocalDateTime.now());

        assertThrows(ConflictException.class,
            () -> examService.abandonExam(ATTEMPT_ID, EMAIL));

        verify(attemptRepository, never()).save(any());
        verify(attemptRepository, never()).finishIfOpen(anyLong(), any());
    }

    @Test
    void abandonRejectsAPracticeRound() {
        // Practice rounds have their own finish endpoint.
        givenAttempt(AttemptType.SUBJECT_PRACTICE);

        assertThrows(NotFoundException.class,
            () -> examService.abandonExam(ATTEMPT_ID, EMAIL));
    }

    @Test
    void abandonRejectsOtherUser() {
        givenAttempt(AttemptType.MOCK_EXAM);

        User otherUser = new User();
        otherUser.setEmail("other@example.test");
        ReflectionTestUtils.setField(otherUser, "id", 99L);
        when(userRepository.findByEmail("other@example.test")).thenReturn(Optional.of(otherUser));

        assertThrows(AccessDeniedException.class,
            () -> examService.abandonExam(ATTEMPT_ID, "other@example.test"));
    }

    @Test
    void abandonedExamCannotBeAnsweredOrSubmittedAfterwards() {
        Attempt exam = givenAttempt(AttemptType.MOCK_EXAM);

        examService.abandonExam(ATTEMPT_ID, EMAIL);

        assertThrows(ConflictException.class,
            () -> examService.saveAnswer(ATTEMPT_ID, 1L, "A", EMAIL));
        assertThrows(ConflictException.class,
            () -> examService.submitExam(submission(), EMAIL));
    }

    @Test
    void startExamClosesAnEarlierOpenExamWithoutScoringIt() {
        when(questionRepository.findAll()).thenReturn(questionBank(100));
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(call -> call.getArgument(0));
        Attempt earlier = new Attempt(user, AttemptType.MOCK_EXAM,
            LocalDateTime.now().minusMinutes(10));
        ReflectionTestUtils.setField(earlier, "id", 7L);
        when(attemptRepository.findByUserAndFinishedAtIsNullAndTypeIn(
            eq(user), eq(Set.of(AttemptType.MOCK_EXAM))))
            .thenReturn(List.of(earlier));

        examService.startExam(EMAIL);

        assertTrue(earlier.isFinished(), "an exam left running is closed by the next start");
        assertFalse(earlier.isScored(), "closed this way it gets no score");
        // Closed through the same atomic ending as abandonment.
        verify(attemptRepository).finishIfOpen(eq(7L), any());
    }

    @Test
    void startExamOnlyAsksForOpenMockExamsToClose() {
        // Only MOCK_EXAM, never practice rounds: starting an exam must not
        // close a practice round, and vice versa (the practice service passes
        // its own types to the same query).
        when(questionRepository.findAll()).thenReturn(questionBank(100));
        givenAttemptIsSavedWithId(42L);

        examService.startExam(EMAIL);

        verify(attemptRepository).findByUserAndFinishedAtIsNullAndTypeIn(
            eq(user), eq(Set.of(AttemptType.MOCK_EXAM)));
    }

    //  The submit response carries `passed`

    @Test
    void submitResponseIncludesPassedFlag() {
        // The mock has 4 questions, so this exam can't reach 70 passed must
        // be false even with all answers correct. Proves the flag is computed
        // through ExamRules.isPassed and that it's on the DTO.
        givenOpenExamWith(
            List.of(question(1), question(2), question(3), question(4)),
            Map.of(1L, "B", 2L, "B", 3L, "B", 4L, "B")
        );

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertFalse(result.isPassed(),
            "a 4-question exam can never reach the 60-of-70 pass mark");
        // Belt and braces: the flag matches the shared rule for these numbers.
        assertEquals(
            examRules.isPassed(result.getCorrectAnswers(), result.getTotalQuestions()),
            result.isPassed()
        );
    }

    @Test
    void submitOfFull70QuestionExamWithSixtyCorrectPasses() {
        List<Question> questions = questionBank(70);
        Map<Long, String> answers = new java.util.HashMap<>();
        for (long id = 1; id <= 60; id++) answers.put(id, "B"); // 60 correct
        Attempt exam = givenOpenExamWith(questions, answers);

        ExamSubmitResponse result = examService.submitExam(submission(), EMAIL);

        assertEquals(60, result.getCorrectAnswers());
        assertEquals(70, result.getTotalQuestions());
        assertTrue(result.isPassed());
        assertEquals(Boolean.TRUE, exam.getPassed(), "the result is saved with the exam");
    }

    @Test
    void startExamNeverPicksQuestionsFromASubjectLeftOutOfTheMockExam() {
        // The bank has 7 questions from a left-out subject and 93 from another.
        // The setting decides, not the subject's name.
        Subject leftOut = new Subject();
        leftOut.setId(99L);
        leftOut.setName("Kursstart");
        leftOut.setIncludedInMockExam(false);

        Subject ekologi = new Subject();
        ekologi.setId(7L);
        ekologi.setName("Ekologi");

        List<Question> bank = new ArrayList<>();
        for (long id = 1; id <= 7; id++) {
            Question q = question(id);
            q.setSubject(leftOut);
            bank.add(q);
        }
        for (long id = 8; id <= 100; id++) {
            Question q = question(id);
            q.setSubject(ekologi);
            bank.add(q);
        }
        when(questionRepository.findAll()).thenReturn(bank);
        givenAttemptIsSavedWithId(42L);

        ExamStartResponse response = examService.startExam(EMAIL);

        assertEquals(70, response.getQuestions().size(),
            "the exam still has 70 questions after filtering");
        // Every chosen question must be from "Ekologi", never the left-out subject.
        response.getQuestions().forEach(q -> assertNotEquals(99L,
            // Find the question in the bank to check its subject id.
            bank.stream()
                .filter(original -> original.getId().equals(q.getId()))
                .findFirst().orElseThrow().getSubject().getId(),
            "question " + q.getId() + " is from the left-out subject"));
    }

    @Test
    void startExamFailsClearlyWhenTooFewQuestionsRemainAfterLeavingSubjectsOut() {
        // 50 from a left-out subject + 50 "Ekologi" = 100 total.
        // After filtering, only 50 questions remain — not enough for a 70-question exam.
        Subject leftOut = new Subject();
        leftOut.setId(99L);
        leftOut.setName("Kursstart");
        leftOut.setIncludedInMockExam(false);

        List<Question> bank = new ArrayList<>();
        for (long id = 1; id <= 50; id++) {
            Question q = question(id);
            q.setSubject(leftOut);
            bank.add(q);
        }
        for (long id = 51; id <= 100; id++) {
            Question q = question(id);
            q.setSubject(subject); // the default "Ekologi" test subject
            bank.add(q);
        }
        when(questionRepository.findAll()).thenReturn(bank);

        assertThrows(ConflictException.class, () -> examService.startExam(EMAIL),
            "should be 409: only 50 questions remain after leaving a subject out");

        verifyNoInteractions(attemptRepository, attemptQuestionRepository);
    }

    // ----- endExpiredExams -----

    /** An open mock exam with the given id, started 70 minutes ago. */
    private Attempt expiredExam(long id) {
        Attempt exam = new Attempt(user, AttemptType.MOCK_EXAM, LocalDateTime.now().minusMinutes(70));
        ReflectionTestUtils.setField(exam, "id", id);
        return exam;
    }

    @Test
    void endExpiredExamsEndsEveryFoundExamWithoutAScore() {
        // Arrange: the repository finds two exams past their deadline
        Attempt first = expiredExam(1L);
        Attempt second = expiredExam(2L);
        when(attemptRepository.findOpenMockExamsPastDeadline(any()))
                .thenReturn(List.of(first, second));

        // Act
        int ended = examService.endExpiredExams();

        // Assert: both closed through finishIfOpen, neither scored
        assertEquals(2, ended);
        verify(attemptRepository).finishIfOpen(eq(1L), any());
        verify(attemptRepository).finishIfOpen(eq(2L), any());
        assertNotNull(first.getFinishedAt());
        assertFalse(first.isScored(), "an exam ended by the cleanup must not count as a result");
        assertFalse(second.isScored(), "an exam ended by the cleanup must not count as a result");
    }

    @Test
    void endExpiredExamsLooksForExamsPastTheirDeadlineNow() {
        when(attemptRepository.findOpenMockExamsPastDeadline(any()))
                .thenReturn(List.of());
        LocalDateTime before = LocalDateTime.now();

        examService.endExpiredExams();

        // Each exam's own deadline is compared with the current time.
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(attemptRepository).findOpenMockExamsPastDeadline(now.capture());
        assertTrue(!now.getValue().isBefore(before) && now.getValue().isBefore(before.plusSeconds(5)),
                "should compare with the current time, was " + now.getValue());
    }

    @Test
    void endExpiredExamsDoesNotCountAnExamTheStudentEndedAtTheSameMoment() {
        // Arrange: the student ended exam 2 just before the cleanup's update
        Attempt first = expiredExam(1L);
        Attempt second = expiredExam(2L);
        when(attemptRepository.findOpenMockExamsPastDeadline(any()))
                .thenReturn(List.of(first, second));
        when(attemptRepository.finishIfOpen(eq(2L), any())).thenReturn(0);

        // Act
        int ended = examService.endExpiredExams();

        // Assert: only the first counts as ended by the cleanup
        assertEquals(1, ended);
        assertNull(second.getFinishedAt(), "the cleanup must not touch an exam it didn't end");
    }
}
