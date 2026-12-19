package com.hunterexam.backend.security;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.LocalDateTime;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class ActiveSessionRefreshIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;

    @Value("${jwt.secret}")
    String jwtSecret;

    @Test
    void oldTokenGetsANewOneInTheHeader() throws Exception {
        // 1. Create a user
        User user = new User();
        user.setEmail("old-token-test@example.test");
        user.setFullName("Old Token");
        user.setPassword("x");
        user.setRole(Role.STUDENT);
        user.setCreatedAt(LocalDateTime.now());
        userRepository.save(user);

        // 2. Create a token that expires in 4 minutes: issued a full lifetime
        //    minus 4 minutes ago, far past the refresh age (1/60 of the lifetime)
        long now = System.currentTimeMillis();
        long fourMinutes = 4 * 60 * 1000;
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        String staleToken = Jwts.builder()
            .subject(user.getEmail())
            .issuedAt(new Date(now - JwtService.TOKEN_LIFETIME_MILLIS + fourMinutes))
            .expiration(new Date(now + fourMinutes))
            .signWith(key, Jwts.SIG.HS256)
            .compact();

        // 3. Hit the endpoint
        var result = mockMvc.perform(get("/api/users/me")
                .header("Authorization", "Bearer " + staleToken))
            .andReturn();

        // 4. Assert the new token is in the header
        String refreshedToken = result.getResponse().getHeader(TokenRefreshFilter.REFRESH_HEADER);
        assertThat(refreshedToken).isNotBlank();
        assertThat(refreshedToken).isNotEqualTo(staleToken);
    }
}
