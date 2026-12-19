package com.hunterexam.backend.service;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.LastAdminException;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.exception.WrongPasswordException;
import com.hunterexam.backend.repository.AttemptQuestionRepository;
import com.hunterexam.backend.repository.AttemptRepository;
import com.hunterexam.backend.repository.FeedbackRepository;
import com.hunterexam.backend.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Deletes a user and everything that identifies them (GDPR right to erasure).
 * <p>
 * The deletion is one transaction: either everything goes, or nothing does.
 * Feedback is kept but de-linked, because it is useful to the course leaders
 * without the sender.
 */
@Service
public class AccountDeletionService {

    private final UserRepository userRepository;
    private final AttemptRepository attemptRepository;
    private final AttemptQuestionRepository attemptQuestionRepository;
    private final FeedbackRepository feedbackRepository;
    private final PasswordConfirmation passwordConfirmation;

    public AccountDeletionService(UserRepository userRepository,
                                  AttemptRepository attemptRepository,
                                  AttemptQuestionRepository attemptQuestionRepository,
                                  FeedbackRepository feedbackRepository,
                                  PasswordConfirmation passwordConfirmation) {
        this.userRepository = userRepository;
        this.attemptRepository = attemptRepository;
        this.attemptQuestionRepository = attemptQuestionRepository;
        this.feedbackRepository = feedbackRepository;
        this.passwordConfirmation = passwordConfirmation;
    }

    /**
     * Deletes the authenticated user's own account. The password is required
     * as re-authentication and must match the stored hash.
     * <p>
     * Before deleting an admin, locks every admin row so that two concurrent
     * admin deletions can't both pass the "there is another admin" check.
     *
     * @throws WrongPasswordException if the password is missing or wrong
     * @throws LastAdminException     if the caller is the only admin
     */
    @Transactional
    public void deleteOwnAccount(String email, String password) {
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new NotFoundException("User not found"));

        passwordConfirmation.require(user, password);

        if (user.getRole() == Role.ADMIN) {
            // Lock every admin row so a concurrent admin deletion waits here
            // until we've counted and committed.
            List<User> admins = userRepository.findByRoleForUpdate(Role.ADMIN);
            if (admins.size() <= 1) {
                throw new LastAdminException();
            }
        }

        User locked = userRepository.findByIdForUpdate(user.getId())
            .orElseThrow(() -> new NotFoundException("User not found"));
        performDeletion(locked);
    }

    /**
     * Admin endpoint: deletes a student account. Admin accounts cannot be
     * deleted through this endpoint.
     */
    @Transactional
    public void deleteStudentAsAdmin(Long targetId, String actingAdminEmail, String password) {
        User actingAdmin = userRepository.findByEmail(actingAdminEmail)
            .orElseThrow(() -> new NotFoundException("User not found"));
        if (actingAdmin.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only administrators can delete participant accounts.");
        }
        passwordConfirmation.require(actingAdmin, password);

        User target = userRepository.findByIdForUpdate(targetId)
            .orElseThrow(() -> new NotFoundException("User not found"));
        if (target.getRole() != Role.STUDENT) {
            throw new AccessDeniedException("Admin accounts cannot be deleted through this endpoint.");
        }
        performDeletion(target);
    }

    /**
     * The actual deletion. Both public methods call this after their own guards.
     * Order matters: children before the parent, so we never rely on database
     * cascade behaviour (the entities don't declare cascade anyway).
     */
    private void performDeletion(User user) {
        Long userId = user.getId();
        // 1) All of the user's attempt questions (answers).
        List<Long> attemptIds = attemptRepository.findIdsByUser(userId);
        if (!attemptIds.isEmpty()) {
            attemptQuestionRepository.deleteByAttemptIds(attemptIds);
        }
        // 2) The attempts themselves (practice rounds + mock exams).
        attemptRepository.deleteByUser(userId);
        // 3) Feedback is kept; drop only the link to the sender.
        feedbackRepository.detachFromSender(user);
        // 4) The user.
        userRepository.delete(user);
    }
}
