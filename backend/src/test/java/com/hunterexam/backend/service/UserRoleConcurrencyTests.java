package com.hunterexam.backend.service;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Concurrent role changes: every administrator demotes a different
 * administrator at the same time, or the last two step down at the same time.
 * Without the lock around the last-administrator check, all of them could read
 * the same count, all pass it, and leave the application without a single
 * administrator. These tests are deliberately not {@code @Transactional}: the
 * requests run in their own transactions on their own threads, exactly like
 * concurrent HTTP calls.
 */
@SpringBootTest
@ActiveProfiles("test")
class UserRoleConcurrencyTests {

    @Autowired private UserRoleService userRoleService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    // The shared test database also holds users created by other tests and the
    // seeded admin, so every test's role changes are put back afterwards.
    private final Map<Long, Role> originalRoles = new HashMap<>();
    private final List<User> created = new ArrayList<>();

    @BeforeEach
    void rememberRoles() {
        userRepository.findAll().forEach(user -> originalRoles.put(user.getId(), user.getRole()));
    }

    @AfterEach
    void putRolesBack() {
        restore(originalRoles, created);
    }

    @Test
    void concurrentDemotionsNeverRemoveEveryAdministrator() throws Exception {
        List<User> admins = currentAdmins();
        if (admins.size() < 2) {
            created.add(saveAdmin("concurrency-extra-admin@example.com"));
            admins = currentAdmins();
        }
        assertTrue(admins.size() >= 2, "the test needs at least two administrators");

        // Every administrator demotes the next one in the list.
        List<Runnable> requests = new ArrayList<>();
        for (int i = 0; i < admins.size(); i++) {
            User actingAdmin = admins.get(i);
            User target = admins.get((i + 1) % admins.size());
            requests.add(() -> userRoleService.changeRole(target.getId(), Role.STUDENT, actingAdmin.getEmail(), null));
        }
        runAtTheSameTime(requests);

        assertTrue(userRepository.countByRole(Role.ADMIN) >= 1,
                "concurrent demotions must never remove every administrator");
    }

    @Test
    void theLastTwoAdministratorsSteppingDownAtOnceLeaveOne() throws Exception {
        // Other administrators are made students, so the two created ones are the last two.
        currentAdmins().forEach(admin -> {
            admin.setRole(Role.STUDENT);
            userRepository.save(admin);
        });
        created.add(saveAdmin("step-down-a@example.com"));
        created.add(saveAdmin("step-down-b@example.com"));
        assertEquals(2, userRepository.countByRole(Role.ADMIN), "the test needs exactly two administrators");

        runAtTheSameTime(created.stream()
                .<Runnable>map(admin -> () -> userRoleService.changeRole(admin.getId(), Role.STUDENT, admin.getEmail(), "secret"))
                .toList());

        assertEquals(1, userRepository.countByRole(Role.ADMIN),
                "exactly one of the two administrators must remain");
    }

    /**
     * Starts every request on its own thread at the same moment and waits for
     * all of them. A refused request (the loser of the race, or the one that
     * would leave no administrator behind) is expected, so its exception is ignored.
     */
    private void runAtTheSameTime(List<Runnable> requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        try {
            CountDownLatch startLine = new CountDownLatch(1);
            List<Future<?>> attempts = new ArrayList<>();
            for (Runnable request : requests) {
                attempts.add(pool.submit(() -> {
                    startLine.await();
                    try {
                        request.run();
                    } catch (Exception refused) {
                        // Expected for all but the winners.
                    }
                    return null;
                }));
            }
            startLine.countDown();
            for (Future<?> attempt : attempts) {
                attempt.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private List<User> currentAdmins() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRole() == Role.ADMIN)
                .toList();
    }

    private User saveAdmin(String email) {
        User admin = new User();
        admin.setEmail(email);
        admin.setFullName("Concurrency Admin");
        admin.setPassword(passwordEncoder.encode("secret"));
        admin.setRole(Role.ADMIN);
        admin.setCreatedAt(LocalDateTime.now());
        return userRepository.save(admin);
    }

    private void restore(Map<Long, Role> originalRoles, List<User> created) {
        originalRoles.forEach((id, role) -> userRepository.findById(id).ifPresent(user -> {
            if (user.getRole() != role) {
                user.setRole(role);
                userRepository.save(user);
            }
        }));
        for (User user : created) {
            if (userRepository.existsById(user.getId())) {
                userRepository.delete(user);
            }
        }
        userRepository.flush();
    }
}
