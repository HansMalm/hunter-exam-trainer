package com.hunterexam.backend.service;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The last two administrators delete their own accounts at the same time.
 * Without the lock around the last-administrator check, both could count two
 * administrators, both pass the check, and leave the application without an
 * administrator. Not {@code @Transactional}: each deletion runs in its own
 * transaction on its own thread, like two concurrent HTTP calls.
 */
@SpringBootTest
@ActiveProfiles("test")
class AccountDeletionConcurrencyTests {

    private static final String PASSWORD = "secret";

    @Autowired private AccountDeletionService accountDeletionService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void lastTwoAdminsDeletingThemselvesAtOnceLeaveOneAdmin() throws Exception {
        // The shared test database holds the seeded admin and users from other
        // tests: other admins are made students for the test and put back after.
        Map<Long, Role> originalRoles = new HashMap<>();
        List<User> created = new ArrayList<>();
        ExecutorService pool = null;

        try {
            userRepository.findAll().forEach(user -> originalRoles.put(user.getId(), user.getRole()));
            userRepository.findAll().stream()
                    .filter(user -> user.getRole() == Role.ADMIN)
                    .forEach(user -> {
                        user.setRole(Role.STUDENT);
                        userRepository.save(user);
                    });

            created.add(saveAdmin("last-admin-a@example.com"));
            created.add(saveAdmin("last-admin-b@example.com"));
            assertEquals(2, userRepository.countByRole(Role.ADMIN), "the test needs exactly two administrators");

            pool = Executors.newFixedThreadPool(2);
            CountDownLatch startLine = new CountDownLatch(1);
            List<Future<?>> attempts = new ArrayList<>();

            for (User admin : created) {
                attempts.add(pool.submit(() -> {
                    startLine.await();
                    try {
                        accountDeletionService.deleteOwnAccount(admin.getEmail(), PASSWORD);
                    } catch (Exception refused) {
                        // The admin who would be the last one is expected to be refused.
                    }
                    return null;
                }));
            }

            startLine.countDown();
            for (Future<?> attempt : attempts) {
                attempt.get(30, TimeUnit.SECONDS);
            }

            assertEquals(1, userRepository.countByRole(Role.ADMIN),
                    "exactly one of the two administrators must remain");
        } finally {
            if (pool != null) {
                pool.shutdownNow();
            }
            restore(originalRoles, created);
        }
    }

    private User saveAdmin(String email) {
        User admin = new User();
        admin.setEmail(email);
        admin.setFullName("Last Admin");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRole(Role.ADMIN);
        admin.setCreatedAt(LocalDateTime.now());
        return userRepository.save(admin);
    }

    private void restore(Map<Long, Role> originalRoles, List<User> created) {
        for (User user : created) {
            if (userRepository.existsById(user.getId())) {
                userRepository.deleteById(user.getId());
            }
        }
        originalRoles.forEach((id, role) -> userRepository.findById(id).ifPresent(user -> {
            if (user.getRole() != role) {
                user.setRole(role);
                userRepository.save(user);
            }
        }));
        userRepository.flush();
    }
}
