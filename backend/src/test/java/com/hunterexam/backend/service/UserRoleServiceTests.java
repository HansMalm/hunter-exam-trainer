package com.hunterexam.backend.service;

import com.hunterexam.backend.dto.LearnerSummaryResponse;
import com.hunterexam.backend.entity.Role;
import com.hunterexam.backend.entity.User;
import com.hunterexam.backend.exception.ConflictException;
import com.hunterexam.backend.exception.LastAdminException;
import com.hunterexam.backend.exception.NotFoundException;
import com.hunterexam.backend.exception.WrongPasswordException;
import com.hunterexam.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserRoleServiceTests {

    @Mock UserRepository userRepository;
    @Mock PasswordConfirmation passwordConfirmation;

    private UserRoleService userRoleService;

    private User actingAdmin;
    private User student;

    @BeforeEach
    void setUp() {
        userRoleService = new UserRoleService(userRepository, passwordConfirmation);

        actingAdmin = user(1L, "Zara Admin", Role.ADMIN);
        student = user(7L, "Anna Andersson", Role.STUDENT);
    }

    private User user(long id, String fullName, Role role) {
        User user = new User();
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(fullName.toLowerCase().replace(' ', '.') + "@example.com");
        user.setRole(role);
        return user;
    }

    /** The service always looks the caller up by the email from the JWT. */
    private void actingAs(User admin) {
        when(userRepository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));
    }

    @Test
    void promotingAStudentMakesThemAnAdministrator() {
        actingAs(actingAdmin);
        when(userRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(student));

        LearnerSummaryResponse result = userRoleService.changeRole(7L, Role.ADMIN, actingAdmin.getEmail(), null);

        assertEquals(Role.ADMIN, student.getRole());
        assertEquals(new LearnerSummaryResponse(7L, "Anna Andersson", Role.ADMIN), result);
        verify(userRepository).save(student);
    }

    @Test
    void demotingAnAdministratorMakesThemAStudent() {
        User other = user(5L, "Bertil Berg", Role.ADMIN);
        actingAs(actingAdmin);
        when(userRepository.findById(5L)).thenReturn(Optional.of(other));
        when(userRepository.findByRoleForUpdate(Role.ADMIN)).thenReturn(List.of(actingAdmin, other));

        LearnerSummaryResponse result = userRoleService.changeRole(5L, Role.STUDENT, actingAdmin.getEmail(), null);

        assertEquals(Role.STUDENT, other.getRole());
        assertEquals(new LearnerSummaryResponse(5L, "Bertil Berg", Role.STUDENT), result);
        verify(userRepository).save(other);
        verifyNoInteractions(passwordConfirmation);
    }

    @Test
    void anAdministratorCanStepDownWhenAnotherAdministratorRemains() {
        User other = user(5L, "Bertil Berg", Role.ADMIN);
        actingAs(actingAdmin);
        when(userRepository.findById(1L)).thenReturn(Optional.of(actingAdmin));
        when(userRepository.findByRoleForUpdate(Role.ADMIN)).thenReturn(List.of(actingAdmin, other));

        LearnerSummaryResponse result = userRoleService.changeRole(1L, Role.STUDENT, actingAdmin.getEmail(), "secret");

        verify(passwordConfirmation).require(actingAdmin, "secret");
        assertEquals(Role.STUDENT, actingAdmin.getRole());
        assertEquals(new LearnerSummaryResponse(1L, "Zara Admin", Role.STUDENT), result);
        verify(userRepository).save(actingAdmin);
    }

    @Test
    void theLastAdministratorCannotStepDown() {
        actingAs(actingAdmin);
        when(userRepository.findById(1L)).thenReturn(Optional.of(actingAdmin));
        when(userRepository.findByRoleForUpdate(Role.ADMIN)).thenReturn(List.of(actingAdmin));

        LastAdminException failure = assertThrows(LastAdminException.class,
                () -> userRoleService.changeRole(1L, Role.STUDENT, actingAdmin.getEmail(), "secret"));

        assertEquals("The last administrator cannot be demoted.", failure.getMessage());
        assertEquals(Role.ADMIN, actingAdmin.getRole());
        verify(userRepository, never()).save(any());
    }

    @Test
    void steppingDownWithAWrongPasswordChangesNothing() {
        actingAs(actingAdmin);
        doThrow(new WrongPasswordException()).when(passwordConfirmation).require(actingAdmin, "wrong");

        assertThrows(WrongPasswordException.class,
                () -> userRoleService.changeRole(1L, Role.STUDENT, actingAdmin.getEmail(), "wrong"));

        assertEquals(Role.ADMIN, actingAdmin.getRole());
        verify(userRepository, never()).findByRoleForUpdate(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void demotingAStudentIsRejected() {
        actingAs(actingAdmin);
        when(userRepository.findById(7L)).thenReturn(Optional.of(student));
        when(userRepository.findByRoleForUpdate(Role.ADMIN)).thenReturn(List.of(actingAdmin));

        ConflictException failure = assertThrows(ConflictException.class,
                () -> userRoleService.changeRole(7L, Role.STUDENT, actingAdmin.getEmail(), null));

        assertEquals("This user is already a student.", failure.getMessage());
    }

    @Test
    void promotingAnAdministratorIsRejected() {
        actingAs(actingAdmin);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(actingAdmin));

        ConflictException failure = assertThrows(ConflictException.class,
                () -> userRoleService.changeRole(1L, Role.ADMIN, actingAdmin.getEmail(), null));

        assertEquals("This user is already an administrator.", failure.getMessage());
    }

    @Test
    void unknownTargetGivesNotFound() {
        actingAs(actingAdmin);
        when(userRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> userRoleService.changeRole(99L, Role.ADMIN, actingAdmin.getEmail(), null));
        assertThrows(NotFoundException.class,
                () -> userRoleService.changeRole(99L, Role.STUDENT, actingAdmin.getEmail(), null));
    }

    @Test
    void onlyAdministratorsCanChangeRoles() {
        when(userRepository.findByEmail(student.getEmail())).thenReturn(Optional.of(student));

        assertThrows(AccessDeniedException.class,
                () -> userRoleService.changeRole(7L, Role.ADMIN, student.getEmail(), null));

        verify(userRepository, never()).findByIdForUpdate(any());
        verify(userRepository, never()).findByRoleForUpdate(any());
    }

    @Test
    void unknownActingUserGivesNotFound() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> userRoleService.changeRole(7L, Role.ADMIN, "ghost@example.com", null));

        verify(userRepository, never()).findByIdForUpdate(any());
        verify(userRepository, never()).findByRoleForUpdate(any());
    }
}
