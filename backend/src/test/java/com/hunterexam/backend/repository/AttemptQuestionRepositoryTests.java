package com.hunterexam.backend.repository;

import com.hunterexam.backend.entity.Attempt;
import com.hunterexam.backend.entity.AttemptQuestion;
import com.hunterexam.backend.entity.AttemptType;
import com.hunterexam.backend.entity.Question;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.Subject;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.projection.CountedAnswer;
import com.hunterexam.backend.repository.projection.LastAnswer;
import com.hunterexam.backend.repository.projection.MockExamScore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the JPQL queries against a real (H2) database:
 * {@code findScoredMockExams} (only scored mock exams count, each exam's score
 * counted from its rows), and {@code findCountedAnswers} and
 * {@code findLastCountedAnswers}, which share the one rule for which answers
 * count.
 */
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
class AttemptQuestionRepositoryTests {

    @Autowired AttemptQuestionRepository attemptQuestions;
    @Autowired AttemptRepository attempts;
    @Autowired QuestionRepository questions;
    @Autowired SubjectRepository subjects;
    @Autowired UserRepository users;

    private final LocalDateTime now = LocalDateTime.now();
    private User student;
    private List<Question> bank;

    @BeforeEach
    void setUp() {
        student = saveUser("student@example.test");
        Subject subject = new Subject();
        subject.setName("Weapons-test");
        subject.setDescription("Weapons-test");
        subjects.saveAndFlush(subject);
        bank = List.of(saveQuestion(subject, 1), saveQuestion(subject, 2),
                saveQuestion(subject, 3), saveQuestion(subject, 4));
    }

    private User saveUser(String email) {
        User user = new User();
        user.setFullName(email);
        user.setEmail(email);
        user.setPassword("irrelevant");
        user.setRole(Role.STUDENT);
        user.setCreatedAt(now);
        return users.saveAndFlush(user);
    }

    private Question saveQuestion(Subject subject, int n) {
        Question question = new Question();
        question.setQuestionText("Question " + n);
        question.setOptionA("A");
        question.setOptionB("B");
        question.setOptionC("C");
        question.setOptionD("D");
        question.setCorrectAnswer("A");
        question.setSubject(subject);
        return questions.saveAndFlush(question);
    }

    /**
     * Saves a 4-question round. {@code answers} holds one entry per question:
     * {@code true} = right, {@code false} = wrong, {@code null} = not answered.
     * The round started 2 hours ago and its answers were given 1 hour ago,
     * i.e. inside the 60 + 2 minute answer window.
     */
    private Attempt saveRound(User user, AttemptType type, LocalDateTime finishedAt,
                              boolean scored, Boolean... answers) {
        return saveRound(user, type, now.minusHours(2), now.minusHours(1),
                finishedAt, scored, answers);
    }

    /**
     * Overload with explicit timestamps, for tests about the answer window:
     * the round started at {@code startedAt} and its answers were given at
     * {@code answeredAt}.
     */
    private Attempt saveRound(User user, AttemptType type, LocalDateTime startedAt,
                              LocalDateTime answeredAt, LocalDateTime finishedAt,
                              boolean scored, Boolean... answers) {
        Attempt attempt = new Attempt(user, type, startedAt);
        attempt.setFinishedAt(finishedAt);
        attempt.setScored(scored);
        attempts.saveAndFlush(attempt);
        for (int i = 0; i < bank.size(); i++) {
            AttemptQuestion row = new AttemptQuestion(attempt, bank.get(i), i + 1);
            if (answers[i] != null) {
                row.recordAnswer(answers[i] ? "A" : "B", answers[i], answeredAt);
            }
            attemptQuestions.saveAndFlush(row);
        }
        return attempt;
    }

    @Test
    void countsEachScoredMockExamFromItsRowsNewestFirst() {
        // Arrange: two scored exams (3 of 4 and 1 of 4, one question unanswered)
        Attempt older = saveRound(student, AttemptType.MOCK_EXAM, now.minusDays(2), true,
                true, true, true, false);
        Attempt newer = saveRound(student, AttemptType.MOCK_EXAM, now.minusDays(1), true,
                true, false, false, null);

        // Act
        List<MockExamScore> scores = attemptQuestions.findScoredMockExams(List.of(student));

        // Assert: one row per exam, newest first, unanswered counts as not correct
        assertEquals(2, scores.size());
        assertEquals(newer.getId(), scores.get(0).attemptId());
        assertEquals(4L, scores.get(0).total());
        assertEquals(1L, scores.get(0).correct());
        assertEquals(25, scores.get(0).score());
        assertEquals(older.getId(), scores.get(1).attemptId());
        assertEquals(3L, scores.get(1).correct());
        assertEquals(student.getId(), scores.get(1).userId());
    }

    @Test
    void leavesOutOpenLateAndPracticeRoundsAndOtherStudents() {
        // Arrange: only the first round should count
        User other = saveUser("other@example.test");
        Attempt scored = saveRound(student, AttemptType.MOCK_EXAM, now, true,
                true, true, true, true);
        saveRound(student, AttemptType.MOCK_EXAM, null, false,              // still open
                true, true, null, null);
        saveRound(student, AttemptType.MOCK_EXAM, now, false,               // late submit: closed, not scored
                true, true, true, true);
        saveRound(student, AttemptType.SUBJECT_PRACTICE, now, false,        // practice round
                true, true, true, true);
        saveRound(other, AttemptType.MOCK_EXAM, now, true,                  // another student
                true, true, true, true);

        // Act
        List<MockExamScore> scores = attemptQuestions.findScoredMockExams(List.of(student));

        // Assert
        assertEquals(1, scores.size());
        assertEquals(scored.getId(), scores.getFirst().attemptId());
    }

    @Test
    void masteryAnswersArePracticeScoredAndEndedExamsButNotOpenOnes() {
        // Arrange: saveRound gives every answer 1 hour after the 2-hour-old
        // start, i.e. inside the answer window
        User other = saveUser("other@example.test");
        saveRound(student, AttemptType.SUBJECT_PRACTICE, null, false,       // practice, still open: counts
                true, false, null, null);
        saveRound(student, AttemptType.MOCK_EXAM, now, true,                // scored exam: counts
                true, true, true, null);
        saveRound(student, AttemptType.MOCK_EXAM, null, false,              // open exam: doesn't
                true, true, true, true);
        saveRound(student, AttemptType.MOCK_EXAM, now, false,               // ended without a result: counts
                true, true, true, true);
        saveRound(other, AttemptType.SUBJECT_PRACTICE, now, false,          // another student: doesn't
                true, true, true, true);

        // Act
        List<CountedAnswer> answers = attemptQuestions.findCountedAnswers(student);

        // Assert: 2 practice + 3 scored + 4 ended-exam answers; unanswered
        // rows left out, open exams and other students too
        assertEquals(9, answers.size());
        assertEquals(8, answers.stream().filter(CountedAnswer::isCorrect).count());
    }

    @Test
    void masteryAnswersLeaveOutAnswersAfterTheExamWindow() {
        // Arrange: three mock exams ended without a result. The answer
        // window is start + 60 minutes limit + 2 minutes grace.
        saveRound(student, AttemptType.MOCK_EXAM,
                now.minusHours(3), now.minusHours(3).plusMinutes(10), now, false,
                true, null, null, null);                                   // start + 10 min: counts
        saveRound(student, AttemptType.MOCK_EXAM,
                now.minusHours(2), now.minusHours(2).plusMinutes(62), now, false,
                true, null, null, null);                                   // exactly the deadline: counts
        saveRound(student, AttemptType.MOCK_EXAM,
                now.minusHours(3), now.minusHours(3).plusMinutes(90), now, false,
                true, null, null, null);                                   // start + 90 min: doesn't

        // Act
        List<CountedAnswer> answers = attemptQuestions.findCountedAnswers(student);

        // Assert: the in-window answers (including the one exactly on the
        // deadline), not the one given after it
        assertEquals(2, answers.size());
    }

    @Test
    void masteryAnswersComeBackOldestFirstForReplay() {
        // Arrange: two practice rounds, the second one's answers half an hour
        // after the first round's
        saveRound(student, AttemptType.SUBJECT_PRACTICE, now, false,
                true, false, true, false);
        saveRound(student, AttemptType.SUBJECT_PRACTICE, now.minusHours(2), now.minusMinutes(30),
                now, false, true, true, true, true);

        // Act
        List<CountedAnswer> answers = attemptQuestions.findCountedAnswers(student);

        // Assert: all 8 answers, ordered by when they were given — the order
        // the mastery replay walks them in
        assertEquals(8, answers.size());
        for (int i = 1; i < answers.size(); i++) {
            assertFalse(answers.get(i - 1).answeredAt().isAfter(answers.get(i).answeredAt()),
                    "answers must come back oldest first");
        }
    }

    @Test
    void abandonedExamsAreNotResultsButTheirInWindowAnswersCount() {
        // Arrange: an abandoned exam is closed and never scored, even
        // though its answers are saved on its rows — but those answers now
        // count toward the statistics.
        saveRound(student, AttemptType.MOCK_EXAM, now, false,
                true, true, false, true);

        // Act
        List<MockExamScore> scores = attemptQuestions.findScoredMockExams(List.of(student));
        List<CountedAnswer> answers = attemptQuestions.findCountedAnswers(student);

        // Assert: no result, but its four in-window answers count (3 right)
        assertTrue(scores.isEmpty());
        assertEquals(4, answers.size());
        assertEquals(3, answers.stream().filter(CountedAnswer::isCorrect).count());
    }

    @Test
    void lastCountedAnswerPerStudentLeavesOutAnswersThatDontCount() {
        // Arrange: whole seconds, so the times compare equal after the
        // database round trip
        LocalDateTime t = now.truncatedTo(ChronoUnit.SECONDS);
        User other = saveUser("other@example.test");
        User idle = saveUser("idle@example.test");
        saveRound(student, AttemptType.SUBJECT_PRACTICE,
                t.minusHours(3), t.minusHours(2), t, false,
                true, null, null, null);                                   // counts: 2 hours ago
        saveRound(student, AttemptType.MOCK_EXAM,
                t.minusHours(2), t.minusMinutes(30), t, false,
                true, null, null, null);                                   // 90 min after start: doesn't
        saveRound(student, AttemptType.MOCK_EXAM,
                t.minusMinutes(20), t.minusMinutes(10), null, false,
                true, null, null, null);                                   // open exam: doesn't
        saveRound(other, AttemptType.SUBJECT_PRACTICE,
                t.minusHours(1), t.minusMinutes(5), t, false,
                true, null, null, null);                                   // counts: 5 minutes ago

        // Act
        Map<Long, LocalDateTime> last = attemptQuestions
                .findLastCountedAnswers(List.of(student, other, idle)).stream()
                .collect(Collectors.toMap(LastAnswer::userId, LastAnswer::answeredAt));

        // Assert: one row per student with a counted answer; none for idle
        assertEquals(Map.of(
                student.getId(), t.minusHours(2),
                other.getId(), t.minusMinutes(5)), last);
    }

    @Test
    void lastActivityForPracticeAndMockExams() {
        // Arrange: practice on questions 1 and 2, then a scored mock exam that
        // answers 1, 2 and 3 again later: question 1 and 2 are answered twice
        LocalDateTime t = now.truncatedTo(ChronoUnit.SECONDS);
        saveRound(student, AttemptType.SUBJECT_PRACTICE,
                t.minusDays(1), t.minusDays(1), t.minusDays(1), false,
                true, false, null, null);
        saveRound(student, AttemptType.MOCK_EXAM,
                t.minusHours(1), t.minusMinutes(30), t.minusMinutes(20), true,
                true, true, false, null);

        // Act
        List<LastAnswer> last = attemptQuestions.findLastCountedAnswers(List.of(student));

        // Assert: last activity is the exam's answer time
        assertEquals(List.of(new LastAnswer(student.getId(), t.minusMinutes(30))), last);
    }
}
