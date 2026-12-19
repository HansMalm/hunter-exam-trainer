package com.hunterexam.backend.security;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves that a role change is effective from the next request on: the
 * authorities of a request are built from the role in the database, not from
 * the (14 days long living) JWT. Without that a
 * demoted administrator would keep using admin endpoints until their token
 * expires.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleChangeSecurityTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User saveUser(String email, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(email);
        user.setPassword(passwordEncoder.encode("secret"));
        user.setRole(role);
        user.setCreatedAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        return jwtService.generateToken(user.getEmail());
    }

    private void changeRole(User actingAdmin, User target, Role newRole) throws Exception {
        mockMvc.perform(put("/api/admin/users/{id}/role", target.getId())
                        .header("Authorization", "Bearer " + tokenFor(actingAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"" + newRole.name() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(newRole.name()));
    }

    @Test
    void demotedAdministratorLosesAdminAccessWithTheTokenItAlreadyHas() throws Exception {
        User actingAdmin = saveUser("acting-admin@example.com", Role.ADMIN);
        User victim = saveUser("victim-admin@example.com", Role.ADMIN);
        String staleToken = tokenFor(victim);

        mockMvc.perform(get("/api/admin/learners")
                        .header("Authorization", "Bearer " + staleToken))
                .andExpect(status().isOk());

        changeRole(actingAdmin, victim, Role.STUDENT);

        // Same token, same request: now rejected, without waiting for expiry.
        mockMvc.perform(get("/api/admin/learners")
                        .header("Authorization", "Bearer " + staleToken))
                .andExpect(status().isForbidden());

        // The token still identifies the user; only the rights changed.
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + staleToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(victim.getEmail()))
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }
}
