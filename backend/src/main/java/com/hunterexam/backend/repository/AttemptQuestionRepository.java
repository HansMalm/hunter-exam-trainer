package com.hunterexam.backend.repository;

import com.hunterexam.backend.repository.projection.CountedAnswer;
import com.hunterexam.backend.repository.projection.LastAnswer;
import com.hunterexam.backend.repository.projection.MockExamScore;
import com.hunterexam.backend.entity.AttemptQuestion;
import com.hunterexam.backend.entity.MockExamTiming;
import com.hunterexam.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttemptQuestionRepository extends JpaRepository<AttemptQuestion, Long> {

    /**
     * The one rule for which answers count toward the statistics, as a JPQL
     * condition. Every practice answer counts. A mock exam answer counts when
     * the exam was scored, or when it ended without a result and the answer
     * was given within the exam's answer window
     * ({@link MockExamTiming#ANSWER_WINDOW_MINUTES} minutes from its start).
     * Unanswered rows and answers in exams still open don't count.
     * <p>
     * Every query that counts answers uses this condition, so the statistics
     * can't drift apart. The query must name the answer {@code q} and its
     * attempt {@code a}.
     * <p>
     * It is in brackets and starts and ends with a space, because a text
     * block drops the space after the {@code AND} written before it.
     */
    String COUNTED_ANSWER = " (q.answeredAt IS NOT NULL"
            + " AND (a.type <> com.hunterexam.backend.entity.AttemptType.MOCK_EXAM"
            + " OR a.scored = true"
            + " OR (a.finishedAt IS NOT NULL"
            + " AND q.answeredAt <= (a.startedAt + "
            + MockExamTiming.ANSWER_WINDOW_MINUTES + " minute)))) ";

    // Spring builds the query from the method name: WHERE attempt.id = ? AND question.id = ?
    Optional<AttemptQuestion> findByAttemptIdAndQuestionId(Long attemptId, Long questionId);

    // All questions of a round, in the order they were given.
    List<AttemptQuestion> findByAttemptIdOrderByPosition(Long attemptId);

    /**
     * Every scored mock exam of the given students, newest first, with its
     * score counted in the database: one row per exam ({@code GROUP BY}),
     * so the page needs one query for all students. Open and late (unscored)
     * exams are left out by {@code a.scored = true}.
     */
    @Query("""
            SELECT new com.hunterexam.backend.repository.projection.MockExamScore(
                a.id, a.user.id, a.finishedAt, a.passed,
                COUNT(q),
                SUM(CASE WHEN q.correct = true THEN 1L ELSE 0L END))
            FROM AttemptQuestion q JOIN q.attempt a
            WHERE a.user IN :users
              AND a.type = com.hunterexam.backend.entity.AttemptType.MOCK_EXAM
              AND a.scored = true
            GROUP BY a.id, a.user.id, a.finishedAt, a.passed
            ORDER BY a.finishedAt DESC
            """)
    List<MockExamScore> findScoredMockExams(@Param("users") Collection<User> users);

    /**
     * Every counted answer of the student ({@link #COUNTED_ANSWER}), oldest
     * first; each stored answer appears at most once.
     * <p>
     * All of history is returned (not only a time slice), because the latest
     * answer per question is what decides mastery, and answers from before a
     * chart's window still decide its starting state. Equal timestamps are
     * ordered by the persisted answer id, so the "latest" answer is stable
     * even when two answers share a timestamp.
     *
     * @param user the student
     * @return their counted answers, ordered by when they were given
     */
    @Query("""
            SELECT new com.hunterexam.backend.repository.projection.CountedAnswer(
                q.question.id, q.question.subject.id, q.answeredAt, q.correct)
            FROM AttemptQuestion q JOIN q.attempt a
            WHERE a.user = :user
              AND """ + COUNTED_ANSWER + """
            ORDER BY q.answeredAt, q.id
            """)
    List<CountedAnswer> findCountedAnswers(@Param("user") User user);

    /**
     * When each of the given students last gave a counted answer: one row
     * per student who has any, so a page needs one query for all students.
     */
    @Query("""
            SELECT new com.hunterexam.backend.repository.projection.LastAnswer(
                a.user.id, MAX(q.answeredAt))
            FROM AttemptQuestion q JOIN q.attempt a
            WHERE a.user IN :users
              AND """ + COUNTED_ANSWER + """
            GROUP BY a.user.id
            """)
    List<LastAnswer> findLastCountedAnswers(@Param("users") Collection<User> users);

    @Modifying
    @Query("delete from AttemptQuestion aq where aq.attempt.id in :attemptIds")
    int deleteByAttemptIds(@Param("attemptIds") Collection<Long> attemptIds);
}
