package com.hunterexam.backend.service;

import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.WrongPasswordException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Re-authentication before a sensitive action (deleting an account, giving up
 * your own admin role): the typed password must match the user's stored one,
 * even though the user is already logged in.
 */
@Component
public class PasswordConfirmation {

    private final PasswordEncoder passwordEncoder;

    public PasswordConfirmation(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * An account without password login (e.g. Google login only) can't be
     * confirmed this way, so it gets the same answer as a wrong password.
     *
     * @throws WrongPasswordException if the password can't be confirmed
     */
    public void require(User user, String password) {
        if (!user.isPasswordLoginEnabled()
            || user.getPassword() == null || user.getPassword().isBlank()
            || password == null || password.isBlank()
            || !passwordEncoder.matches(password, user.getPassword())) {
            throw new WrongPasswordException();
        }
    }
}
