package com.celehub.backend.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.celehub.backend.common.AppException;
import com.celehub.backend.mail.MailService;
import com.celehub.backend.storage.ImageProcessor;
import com.celehub.backend.storage.StorageService;
import com.celehub.backend.user.dto.UpdateUserRequest;
import com.celehub.backend.user.dto.UserDto;

@ExtendWith(MockitoExtension.class)
class UserUpdateTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private MailService mailService;
    @Mock private StorageService storageService;
    @Mock private ImageProcessor imageProcessor;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder, mailService, storageService, imageProcessor);
    }

    @Test
    void updateUser_validNonAdmin_updatesFields() {
        User u = new User();
        u.setId(5L);
        u.setFullName("Old Name");
        u.setEmail("old@celehub.vn");
        u.setRole(Role.STUDENT);

        when(userRepository.findById(5L)).thenReturn(Optional.of(u));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("new@celehub.vn", 5L)).thenReturn(false);

        UserDto dto = userService.updateUser(5L, new UpdateUserRequest("  New Name  ", "  NEW@celehub.vn ", "  "));

        assertEquals("New Name", dto.fullName());
        assertEquals("new@celehub.vn", dto.email());
        assertNull(dto.phone());
        assertEquals(Role.STUDENT, dto.role());
        verify(userRepository).save(u);
    }

    @Test
    void updateUser_duplicateEmail_throwsConflict() {
        User u = new User();
        u.setId(5L);
        u.setRole(Role.TEACHER);

        when(userRepository.findById(5L)).thenReturn(Optional.of(u));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("taken@celehub.vn", 5L)).thenReturn(true);

        AppException ex = assertThrows(AppException.class, () ->
                userService.updateUser(5L, new UpdateUserRequest("Teacher", "taken@celehub.vn", "0901234567")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(userRepository, never()).save(u);
    }

    @Test
    void updateUser_adminAccount_throwsForbidden() {
        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        AppException ex = assertThrows(AppException.class, () ->
                userService.updateUser(1L, new UpdateUserRequest("Admin", "admin@celehub.vn", null)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(userRepository, never()).save(admin);
    }
}
