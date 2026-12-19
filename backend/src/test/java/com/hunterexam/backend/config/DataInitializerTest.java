package com.hunterexam.backend.config;

import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.repository.QuestionRepository;
import com.hunterexam.backend.repository.SubjectRepository;
import com.hunterexam.backend.repository.UserRepository;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test class for verifying the behaviour of DataInitializer regarding admin management.
 */
public class DataInitializerTest {

    private SubjectRepository subjectRepository;
    private QuestionRepository questionRepository;
    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private ObjectMapper objectMapper;
    private DataInitializer dataInitializer;

    @BeforeEach
    void setUp() {
        subjectRepository = mock(SubjectRepository.class);
        questionRepository = mock(QuestionRepository.class);
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        objectMapper = mock(ObjectMapper.class);

        dataInitializer = new DataInitializer(
                subjectRepository,
                questionRepository,
                userRepository,
                passwordEncoder,
                objectMapper
        );
    }

    @Test
    void testDoesNotModifyExistingAdminsWhenMultipleAdminsExist() throws Exception {
        when(subjectRepository.count()).thenReturn(1L);
        when(questionRepository.count()).thenReturn(1L);
        when(userRepository.countByRole(Role.ADMIN)).thenReturn(2L);

        ReflectionTestUtils.setField(dataInitializer, "adminEmail", "newadmin@example.com");
        ReflectionTestUtils.setField(dataInitializer, "adminPassword", "securepassword");

        dataInitializer.run();

        verify(userRepository, never()).save(any(User.class));
    }
}
