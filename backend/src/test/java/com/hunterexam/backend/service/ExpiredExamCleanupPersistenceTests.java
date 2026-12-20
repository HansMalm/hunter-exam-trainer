package com.hunterexam.backend.service;

import com.hunterexam.backend.domain.ExamRules;
import com.hunterexam.backend.entity.Attempt;
import com.hunterexam.backend.entity.AttemptQuestion;
import com.hunterexam.backend.entity.AttemptType;
import com.hunterexam.backend.entity.Question;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.Subject;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.AttemptRepository;
import com.hunterexam.backend.repository.QuestionRepository;
import com.hunterexam.backend.repository.SubjectRepository;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.repository.projection.CountedAnswer;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests {@link ExamService#endExpiredExams} against a real (H2) database:
 * a mock exam left open past its deadline is ended without a result, its
 * answers within the time limit then count in the statistics, and running
 * the cleanup again counts nothing twice. Exams still within their time and
 * practice rounds are left alone.
 */
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@Import(ExamService.class)
// The test slice skips the app's property scan; ExamService needs the exam rules.
@EnableConfigurationProperties(ExamRules.class)
class ExpiredExamCleanupPersistenceTests {

    @Autowired ExamService examService;
    @Autowired AttemptRepository attempts;
    @Autowired AttemptQuestionRepository attemptQuestions;
    @Autowired QuestionRepository questions;
    @Autowired SubjectRepository subjects;
    @Autowired UserRepository users;
    @Autowired EntityManager entityManager;

    private final LocalDateTime now = LocalDateTime.now();
    private User student;
    private final List<Question> bank = new ArrayList<>();

    @BeforeEach
    void setUp() {
        student = new User();
        student.setFullName("Student");
        student.setEmail("student@example.test");
        student.setPassword("irrelevant");
        student.setRole(Role.STUDENT);
        student.setCreatedAt(now);
        users.saveAndFlush(student);

        Subject subject = new Subject();
        subject.setName("Cleanup-test");
        subject.setDescription("Cleanup-test");
        subjects.saveAndFlush(subject);
        for (int n = 1; n <= 4; n++) {
            Question question = new Question();
            question.setQuestionText("Question " + n);
            question.setOptionA("A");
            question.setOptionB("B");
            question.setOptionC("C");
            question.setOptionD("D");
            question.setCorrectAnswer("A");
            question.setSubject(subject);
            bank.add(questions.saveAndFlush(question));
        }
    }

    /**
     * Saves an open round started {@code minutesAgo} minutes ago. Each entry
     * of {@code answeredAfter} is one answered question: the minutes after the
     * start when it was answered (all answers are right).
     */
    private Attempt saveOpenRound(AttemptType type, long minutesAgo, long... answeredAfter) {
        LocalDateTime startedAt = now.minusMinutes(minutesAgo);
        Attempt attempt = attempts.saveAndFlush(new Attempt(student, type, startedAt));
        for (int i = 0; i < answeredAfter.length; i++) {
            AttemptQuestion row = new AttemptQuestion(attempt, bank.get(i), i + 1);
            row.recordAnswer("A", true, startedAt.plusMinutes(answeredAfter[i]));
            attemptQuestions.saveAndFlush(row);
        }
        return attempt;
    }

    private Attempt reload(Attempt attempt) {
        return attempts.findById(attempt.getId()).orElseThrow();
    }

    @Test
    void endsAnExpiredExamOnceAndCountsItsInWindowAnswersOnce() {
        // Arrange: an exam started 70 minutes ago and never ended. Three
        // answers inside the 62-minute window, one after it (doesn't count).
        Attempt expired = saveOpenRound(AttemptType.MOCK_EXAM, 70, 10, 20, 30, 65);
        // Not touched: an exam still within its time, and an old practice round.
        Attempt running = saveOpenRound(AttemptType.MOCK_EXAM, 30, 5);
        Attempt practice = saveOpenRound(AttemptType.SUBJECT_PRACTICE, 180, 5);

        // Act: the cleanup runs twice (e.g. at startup and 5 minutes later)
        int firstRun = examService.endExpiredExams();
        int secondRun = examService.endExpiredExams();
        entityManager.flush();
        entityManager.clear();

        // Assert: only the expired exam is ended, once, without a result
        assertEquals(1, firstRun);
        assertEquals(0, secondRun);
        assertNotNull(reload(expired).getFinishedAt());
        assertFalse(reload(expired).isScored(), "an exam ended by the cleanup must not count as a result");
        assertNull(reload(running).getFinishedAt(), "an exam within its time must stay open");
        assertNull(reload(practice).getFinishedAt(), "practice rounds are never ended by the cleanup");

        // ...and its three in-window answers now count, once each, next to
        // the practice answer (the running exam's answer doesn't count yet)
        List<CountedAnswer> counted = attemptQuestions.findCountedAnswers(student);
        assertEquals(4, counted.size());
    }
}
