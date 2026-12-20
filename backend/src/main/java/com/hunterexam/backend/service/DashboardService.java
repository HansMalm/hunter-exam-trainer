package com.hunterexam.backend.service;

import com.hunterexam.backend.domain.ExamRules;
import com.hunterexam.backend.dto.DashboardResponse;
import com.hunterexam.backend.dto.RecentActivityResponse;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.repository.projection.MockExamScore;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;


/**
 * Fetch dashboard details.
 * <p>
 * The mock exam cards (number of exams and best score) and the
 * recent mock exams. Both come from scored mock exams only (open and late
 * exams never produce a score).
 */
@Service
public class DashboardService {

    private final UserRepository userRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final ExamRules examRules;

    public DashboardService(
            UserRepository userRepository,
            AttemptQuestionRepository attemptQuestionRepository,
            ExamRules examRules
    ) {
        this.userRepository = userRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.examRules = examRules;
    }

    /**
     * Retrieves dashboard summary details for the given user.
     *
     * @param email user's email id
     * @return the dashboard response
     */
    public DashboardResponse getDashboard(String email) {

        User user = findUser(email);

        List<MockExamScore> exams = attemptQuestionRepository.findScoredMockExams(List.of(user));

        // The best exam is the one with the highest score (percentage), so an
        // exam with a different question count compares fairly. On a tie, the
        // newest (the list is newest first, and max keeps the first).
        Optional<MockExamScore> best = exams.stream()
                .max(Comparator.comparingLong(MockExamScore::score));

        return new DashboardResponse(
                exams.size(),
                best.map(MockExamScore::correct).orElse(0L),
                best.map(MockExamScore::total).orElse(0L),
                best.map(exam -> exam.isPassed(examRules)).orElse(false)
        );
    }

    /**
     * The user's 5 most recent scored mock exams. The id is the exam's attempt id.
     * Pass/fail is the result saved when the exam was scored (see
     * {@link MockExamScore#isPassed}).
     *
     * @param email user's email id
     * @return the list of recent activity response
     */
    public List<RecentActivityResponse> getRecentActivity(String email) {

        User user = findUser(email);

        // The query returns newest first.
        return attemptQuestionRepository.findScoredMockExams(List.of(user)).stream()
                .limit(5)
                .map(exam -> new RecentActivityResponse(
                        exam.attemptId(),
                        exam.correct(),
                        exam.total(),
                        exam.score(),
                        exam.isPassed(examRules),
                        exam.finishedAt()
                ))
                .toList();
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}
