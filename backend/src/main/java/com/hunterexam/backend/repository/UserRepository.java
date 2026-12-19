package com.hunterexam.backend.repository;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.email = :email")
    Optional<User> findByEmailForPasswordReset(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.passwordResetTokenHash = :hash")
    Optional<User> findByPasswordResetTokenHash(@Param("hash") String hash);

    /**
     * Clears the user's reset token, but only if it is still the given one, so a
     * newer token from a later request is never cleared by mistake.
     *
     * @return 1 if the token was cleared, 0 if the user has another token or none
     */
    @Transactional
    @Modifying
    @Query("update User u set u.passwordResetTokenHash = null, u.passwordResetExpiresAt = null "
            + "where u.id = :id and u.passwordResetTokenHash = :hash")
    int clearPasswordResetToken(@Param("id") Long id, @Param("hash") String hash);

    /** Counts every user with the role, regardless of login flags such as passwordLoginEnabled. */
    long countByRole(Role role);

    /**
     * Locks every user with the given role for the rest of the transaction.
     * <p>
     * Demotions use this so that two concurrent requests cannot both count the
     * same administrators and then remove all of them: the second request waits
     * here until the first one commits and then sees the updated count.
     * The result is ordered by id, so concurrent callers lock the rows in the
     * same order.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role = :role order by u.id")
    List<User> findByRoleForUpdate(@Param("role") Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

}
