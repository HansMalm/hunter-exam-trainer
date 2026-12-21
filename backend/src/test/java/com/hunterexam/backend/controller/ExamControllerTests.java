package com.hunterexam.backend.controller;

import com.hunterexam.backend.exception.ExamAlreadyEndedException;
import com.hunterexam.backend.exception.ExamTimeLimitExceededException;
import com.hunterexam.backend.service.ExamService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer tests for {@link ExamController}: the real SecurityConfig and
 * controller run, but the service behind them is a mock. Requests are sent
 * with MockMvc, a fake HTTP client, so no server or database is started.
 */
@WebMvcTest(ExamController.class)
class ExamControllerTests extends ControllerTestBase {

    private static final String EMAIL = "student@example.test";

    @MockitoBean ExamService examService;

    @Test
    void loggedOutUserCannotStartAnExam() throws Exception {
        // Act + Assert: a request with no token at all
        mvc.perform(post("/api/exam/start"))
                .andExpect(status().isUnauthorized());

        // The request is stopped by security before it reaches the controller
        verifyNoInteractions(examService);
    }

    @Test
    void loggedInStudentCanStartAnExam() throws Exception {
        // Act + Assert: jwt() fakes a request with a valid token for a student,
        // so we don't need JwtService or the real secret here
        mvc.perform(post("/api/exam/start")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isOk());

        // Together with the test above, this pins the rule from both sides:
        // logged out is blocked, logged in gets through
    }

    @Test
    void loggedOutUserCannotAbandonAnExam() throws Exception {
        mvc.perform(post("/api/exam/7/abandon"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(examService);
    }

    @Test
    void studentCanAbandonTheirExam() throws Exception {
        // The email comes from the token; there is no body to trust.
        mvc.perform(post("/api/exam/7/abandon")
                        .with(jwt().jwt(token -> token.subject(EMAIL))))
                .andExpect(status().isNoContent());

        verify(examService).abandonExam(7L, EMAIL);
    }

    @Test
    void abandoningAnAlreadyEndedExamIsAConflict() throws Exception {
        // e.g. the exam was already submitted or abandoned in another tab.
        doThrow(new ExamAlreadyEndedException(true))
                .when(examService).abandonExam(7L, EMAIL);

        mvc.perform(post("/api/exam/7/abandon")
                        .with(jwt().jwt(token -> token.subject(EMAIL))))
                .andExpect(status().isConflict());
    }

    @Test
    void lateSubmitIsABadRequestWithItsOwnCode() throws Exception {
        when(examService.submitExam(any(), eq(EMAIL)))
                .thenThrow(new ExamTimeLimitExceededException("Too late"));

        mvc.perform(post("/api/exam/submit")
                        .with(jwt().jwt(token -> token.subject(EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\": 7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EXAM_TIME_EXPIRED"));
    }

    @Test
    void submittingAnEndedExamIsAConflictWithItsOwnCode() throws Exception {
        when(examService.submitExam(any(), eq(EMAIL)))
                .thenThrow(new ExamAlreadyEndedException(false));

        mvc.perform(post("/api/exam/submit")
                        .with(jwt().jwt(token -> token.subject(EMAIL)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"attemptId\": 7}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EXAM_ALREADY_ENDED"));
    }
}
