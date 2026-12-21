package com.hunterexam.backend.repository;

import com.hunterexam.backend.entity.Attempt;
import com.hunterexam.backend.entity.AttemptType;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests the queries that close exams left running: only the given
 * user's open attempts of the given types come back, so starting a new exam
 * can never touch a scored exam, a finished exam, a practice round, or
 * another student's attempts — and {@code finishIfOpen}, the atomic close
 * an exam-ending must win to count its answers, closes an exam
 * exactly once.
 */
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
class AttemptRepositoryTests {

    @Autowired AttemptRepository attempts;
    @Autowired UserRepository users;
    @Autowired EntityManager entityManager;

    private final LocalDateTime now = LocalDateTime.now();
    private User student;

    @BeforeEach
    void setUp() {
        student = saveUser("student@example.test");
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

    private Attempt save(User user, AttemptType type, LocalDateTime finishedAt, boolean scored) {
        Attempt attempt = new Attempt(user, type, now.minusHours(1));
        attempt.setFinishedAt(finishedAt);
        attempt.setScored(scored);
        return attempts.saveAndFlush(attempt);
    }

    @Test
    void onlyTheUsersOpenExamsOfTheGivenTypesComeBack() {
        // Arrange: only the first attempt should come back
        Attempt open = save(student, AttemptType.MOCK_EXAM, null, false);
        save(student, AttemptType.MOCK_EXAM, now, true);            // scored: finished
        save(student, AttemptType.MOCK_EXAM, now, false);           // abandoned: finished
        save(student, AttemptType.SUBJECT_PRACTICE, null, false);   // open, but another type
        save(saveUser("other@example.test"), AttemptType.MOCK_EXAM, null, false); // another student

        // Act
        List<Attempt> openExams = attempts.findByUserAndFinishedAtIsNullAndTypeIn(
                student, Set.of(AttemptType.MOCK_EXAM));

        // Assert
        assertEquals(List.of(open), openExams);
    }

    private Attempt saveStarted(User user, AttemptType type, LocalDateTime startedAt, LocalDateTime finishedAt) {
        Attempt attempt = new Attempt(user, type, startedAt);
        attempt.setFinishedAt(finishedAt);
        return attempts.saveAndFlush(attempt);
    }

    private Attempt saveWithDeadline(LocalDateTime startedAt, LocalDateTime answerDeadline) {
        Attempt attempt = new Attempt(student, AttemptType.MOCK_EXAM, startedAt);
        attempt.setAnswerDeadline(answerDeadline);
        return attempts.saveAndFlush(attempt);
    }

    @Test
    void onlyOpenExamsPastTheirDeadlineComeBackForEveryUser() {
        // Arrange: exams without a saved deadline use the old 62-minute window
        Attempt expired = saveStarted(student, AttemptType.MOCK_EXAM, now.minusMinutes(63), null);
        Attempt otherStudents = saveStarted(saveUser("other@example.test"), AttemptType.MOCK_EXAM, now.minusHours(5), null);
        Attempt pastSavedDeadline = saveWithDeadline(now.minusMinutes(40), now.minusMinutes(1));
        saveWithDeadline(now.minusMinutes(80), now.plusMinutes(10));                     // longer limit, still running
        saveStarted(student, AttemptType.MOCK_EXAM, now.minusMinutes(30), null);         // still within its time
        saveStarted(student, AttemptType.MOCK_EXAM, now.minusHours(2), now);             // already ended
        saveStarted(student, AttemptType.RANDOM_PRACTICE, now.minusHours(2), null);      // open, but practice

        // Act
        List<Attempt> found = attempts.findOpenMockExamsPastDeadline(now);

        // Assert
        assertEquals(Set.of(expired, otherStudents, pastSavedDeadline), Set.copyOf(found));
    }

    @Test
    void finishIfOpenClosesAnOpenExamExactlyOnce() {
        Attempt open = save(student, AttemptType.MOCK_EXAM, null, false);
        // Databases store timestamps with microsecond precision.
        LocalDateTime closedAt = now.truncatedTo(ChronoUnit.MICROS);

        // Act + Assert: the first close wins and stamps the finish time...
        assertEquals(1, attempts.finishIfOpen(open.getId(), closedAt));
        entityManager.flush();
        entityManager.clear();

        // ...while every later close of the same exam finds it finished and
        // changes nothing — the latch that keeps answers from being counted
        // twice.
        assertEquals(0, attempts.finishIfOpen(open.getId(), closedAt.plusMinutes(1)));
        entityManager.flush();
        entityManager.clear();

        Attempt reloaded = attempts.findById(open.getId()).orElseThrow();
        assertEquals(closedAt, reloaded.getFinishedAt());
        assertFalse(reloaded.isScored(), "closing without a score must not score it");
    }
}
