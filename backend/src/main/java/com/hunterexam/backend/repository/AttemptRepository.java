package com.hunterexam.backend.repository;

import com.hunterexam.backend.entity.Attempt;
import com.hunterexam.backend.entity.AttemptType;
import com.hunterexam.backend.entity.MockExamTiming;
import com.hunterexam.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    /**
     * A mock exam's answer deadline as a JPQL expression: the deadline saved
     * at its start, or, for an exam started before deadlines were saved, the
     * window of that time. Same rule as {@link Attempt#answerDeadlineOrLegacy()}.
     * The query must name the attempt {@code a}. Starts and ends with a space.
     */
    String ANSWER_DEADLINE = " COALESCE(a.answerDeadline, (a.startedAt + "
            + MockExamTiming.LEGACY_ANSWER_WINDOW_MINUTES + " minute)) ";

    // The user's running rounds of the given types: WHERE user = ? AND finishedAt IS NULL AND type IN (...)
    List<Attempt> findByUserAndFinishedAtIsNullAndTypeIn(User user, Collection<AttemptType> types);

    /**
     * Every user's running mock exams whose answer deadline
     * ({@link #ANSWER_DEADLINE}) has passed: exams that were never ended.
     */
    @Query("""
            SELECT a FROM Attempt a
            WHERE a.finishedAt IS NULL
              AND a.type = com.hunterexam.backend.entity.AttemptType.MOCK_EXAM
              AND""" + ANSWER_DEADLINE + """
            < :now
            """)
    List<Attempt> findOpenMockExamsPastDeadline(@Param("now") LocalDateTime now);

    /**
     * Closes the attempt if it is still open: sets {@code finishedAt} only
     * when it is still {@code null}, and reports whether this call was the
     * one that closed it ({@code 1}) or found it already closed ({@code 0}).
     * <p>
     * The conditional update is the exam-ending latch: of several
     * concurrent endings of the same exam (abandon, late submit, the next
     * exam's cleanup) exactly one gets {@code 1} back, and only that one
     * counts the answers into the statistics. Because the update and the
     * counting happen in the same transaction, no answer can be counted
     * twice, and an exam already closed by a scored submit can't be counted
     * again through an unscored ending.
     */
    @Modifying
    @Query("""
            UPDATE Attempt a
            SET a.finishedAt = :finishedAt
            WHERE a.id = :id AND a.finishedAt IS NULL
            """)
    int finishIfOpen(@Param("id") Long id, @Param("finishedAt") LocalDateTime finishedAt);

    /**
     * True if the attempt has been scored. Asks the database, so it also sees
     * a submit by another request after this one loaded the attempt.
     */
    boolean existsByIdAndScoredTrue(Long id);

    @Query("select a.id from Attempt a where a.user.id = :userId")
    List<Long> findIdsByUser(@Param("userId") Long userId);

    @Modifying
    @Query("delete from Attempt a where a.user.id = :userId")
    int deleteByUser(@Param("userId") Long userId);

}
