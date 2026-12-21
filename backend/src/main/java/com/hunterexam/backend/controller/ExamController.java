package com.hunterexam.backend.controller;

import com.hunterexam.backend.dto.ExamSubmitResponse;
import com.hunterexam.backend.dto.ExamStartResponse;
import com.hunterexam.backend.dto.ExamSubmitRequest;
import com.hunterexam.backend.service.ExamService;
import com.hunterexam.backend.dto.ExamAnswerRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the mock hunter exam.
 * <p>
 * Provides endpoints for starting a mock exam, saving answers as they are
 * given, and submitting the completed exam for evaluation.
 */
@RestController
@RequestMapping("/api/exam")
public class ExamController {

    private final ExamService examService;

    public ExamController(ExamService examService) {
        this.examService = examService;
    }

    /**
     * Starts a new mock exam.
     * <p>
     * The service selects the exam's questions and returns them without
     * exposing the correct answers to the client.
     *
     * @param authentication authentication info from Spring Security
     * @return the exam's attempt id and its questions
     */
    @PostMapping("/start")
    public ExamStartResponse startExam(Authentication authentication) {
        return examService.startExam(authentication.getName());
    }

    /**
     * Saves (or changes) a single answer in the running mock exam.
     * <p>
     * Called as the user answers each question, so a lost connection,
     * expired token, or closed tab does not lose the attempt. Protected
     * by the same ownership rules as submit.
     *
     * @param authentication authentication info from Spring Security
     * @param attemptId      the exam's attempt id
     * @param request        the question id and chosen answer
     * @return 204 No Content on success
     */
    @PostMapping("/{attemptId}/answer")
    public ResponseEntity<Void> saveAnswer(
        Authentication authentication,
        @PathVariable Long attemptId,
        @Valid @RequestBody ExamAnswerRequest request
    ) {
        examService.saveAnswer(
            attemptId,
            request.getQuestionId(),
            request.getAnswer(),
            authentication.getName()
        );
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/submit")
    public ExamSubmitResponse submitExam(
            Authentication authentication,
            @RequestBody ExamSubmitRequest request
    ) {
        return examService.submitExam(request, authentication.getName());
    }

    /**
     * Ends a running mock exam without scoring it.
     * <p>
     * Called when the student confirms leaving the exam page (menu link,
     * browser back). The exam is closed with no result: it can't be
     * answered or submitted afterwards, and it doesn't count as a scored
     * exam in the dashboard or statistics. Protected by the same ownership
     * rules as submit.
     *
     * @param authentication authentication info from Spring Security
     * @param attemptId      the exam's attempt id
     * @return 204 No Content on success
     */
    @PostMapping("/{attemptId}/abandon")
    public ResponseEntity<Void> abandonExam(
        Authentication authentication,
        @PathVariable Long attemptId
    ) {
        examService.abandonExam(attemptId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
