package com.hunterexam.backend.controller;

import com.hunterexam.backend.config.DataInitializer;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.UserRepository;
import com.hunterexam.backend.service.PasswordResetEmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Drives the real forgot-password endpoint (controller, service, limits) against
 * the H2 test database. A limited request must look exactly like an allowed one.
 * <p>
 * The address bookkeeping lives in a singleton limiter, so every test uses its own
 * addresses instead of relying on test order. Email delivery is mocked, so no email
 * can leave the test run.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ForgotPasswordRateLimitHttpTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    @MockitoBean DataInitializer dataInitializer;
    @MockitoBean PasswordResetEmailService emails;

    private record Answer(int status, String body) {
    }

    @BeforeEach
    void setUp() {
        users.deleteAll();
    }

    private void register(String email) {
        User user = new User();
        user.setFullName("Rate Limit Student");
        user.setEmail(email);
        user.setPassword(encoder.encode("old-password"));
        user.setRole(Role.STUDENT);
        user.setCreatedAt(LocalDateTime.now());
        users.save(user);
    }

    private Answer forgotPassword(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andReturn();
        return new Answer(result.getResponse().getStatus(), result.getResponse().getContentAsString());
    }

    @Test
    void limitedRequestsGetTheSameStatusAndBodyAsAllowedOnes() throws Exception {
        register("registered@example.test");

        Answer registeredFirst = forgotPassword("registered@example.test");
        Answer unknownFirst = forgotPassword("unregistered@example.test");
        assertEquals(200, registeredFirst.status());
        assertEquals(registeredFirst.body(), unknownFirst.body());

        // Inside the 60 s window: refused by the limit, but the answer is the same.
        Answer registeredSecond = forgotPassword("registered@example.test");
        Answer unknownSecond = forgotPassword("unregistered@example.test");
        assertEquals(registeredFirst, registeredSecond);
        assertEquals(registeredFirst, unknownSecond);

        // Only the first request for the registered address produced an email. It is
        // sent in the background, so wait for it.
        ArgumentCaptor<String> recipients = ArgumentCaptor.forClass(String.class);
        verify(emails, timeout(5000).times(1)).sendPasswordReset(recipients.capture(), anyString());
        assertEquals("registered@example.test", recipients.getValue());
    }

    @Test
    void answersWithoutWaitingForTheMailServer() throws Exception {
        register("slow@example.test");
        // A mail server that takes 2 seconds, like a slow SMTP connection.
        doAnswer(invocation -> {
            Thread.sleep(2000);
            return null;
        }).when(emails).sendPasswordReset(anyString(), anyString());

        long start = System.nanoTime();
        Answer answer = forgotPassword("slow@example.test");
        long millis = Duration.ofNanos(System.nanoTime() - start).toMillis();

        assertEquals(200, answer.status());
        assertTrue(millis < 1000, "the answer waited for the mail server: " + millis + " ms");
        // The email still goes out, in the background.
        verify(emails, timeout(5000)).sendPasswordReset(eq("slow@example.test"), anyString());
    }
}
