package com.user.identity.service;

import com.user.AbstractPostgresTest;
import com.user.identity.dto.user.UserProfileUpdateRequest;
import com.user.identity.dto.user.UserResponse;
import com.user.identity.entity.User;
import com.user.identity.exception.UserProfileValidationException;
import com.user.identity.repository.UserRepository;
import com.user.security.authentication.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class UserProfileServiceIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private UserProfileService userProfileService;

    @Autowired
    private UserRepository userRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(UUID userId) {
        AuthenticatedUser principal = new AuthenticatedUser(
                userId,
                UUID.randomUUID()
        );

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal,
                        null,
                        List.of()
                )
        );
    }

    @Test
    @DisplayName("Should persist profile update in database")
    void test_01(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", null, null);

        userProfileService.updateProfile(savedUser.getId(), request);


        User updatedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                        .orElseThrow();

        assertThat(updatedUser.getDisplayName()).isEqualTo("Jonathan Doe");
        assertThat(updatedUser.getFirstName()).isEqualTo("John");
        assertThat(updatedUser.getLastName()).isEqualTo("Doe");
    }
    @Test
    @DisplayName("Should persist all profile fields update in database")
    void test_02(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", "Jonathan", "James");

        userProfileService.updateProfile(savedUser.getId(), request);


        User updatedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(updatedUser.getDisplayName()).isEqualTo("Jonathan Doe");
        assertThat(updatedUser.getFirstName()).isEqualTo("Jonathan");
        assertThat(updatedUser.getLastName()).isEqualTo("James");
    }
    @Test
    @DisplayName("Should persist all profile fields update in database")
    void test_03(){
        User user1 = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );
        User user2 = new User(
                "Maria Silva",
                "Maria",
                "Silva",
                Clock.systemUTC()
        );

        User savedUser1 = userRepository.saveAndFlush(user1);
        User savedUser2 = userRepository.saveAndFlush(user2);

        authenticateAs(savedUser1.getId());

        UserProfileUpdateRequest request1 =
                new UserProfileUpdateRequest("Jonathan Doe", "Jonathan", "James");

        userProfileService.updateProfile(savedUser1.getId(), request1);

        User updatedUser1 = userRepository.findByIdAndDeletedAtIsNull(savedUser1.getId())
                .orElseThrow();

        User updatedUser2 = userRepository.findByIdAndDeletedAtIsNull(savedUser2.getId())
                .orElseThrow();

        assertThat(updatedUser1.getDisplayName()).isEqualTo("Jonathan Doe");
        assertThat(updatedUser1.getFirstName()).isEqualTo("Jonathan");
        assertThat(updatedUser1.getLastName()).isEqualTo("James");

        assertThat(updatedUser2.getDisplayName()).isEqualTo("Maria Silva");
        assertThat(updatedUser2.getFirstName()).isEqualTo("Maria");
        assertThat(updatedUser2.getLastName()).isEqualTo("Silva");
    }
    @Test
    @DisplayName("Should persist all profile fields update in database")
    void test_04(){
        UUID userId = UUID.randomUUID();

        authenticateAs(userId);

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", "Jonathan", "James");

        assertThatThrownBy(() -> userProfileService.updateProfile(userId, request))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    @DisplayName("Should not persist profile update when validation fails")
    void test_05(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("J".repeat(121), null, null);

        assertThatThrownBy(() -> userProfileService.updateProfile(savedUser.getId(), request))
                .isInstanceOf(UserProfileValidationException.class);

        User unchangedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(unchangedUser.getDisplayName()).isEqualTo("John Doe");
        assertThat(unchangedUser.getFirstName()).isEqualTo("John");
        assertThat(unchangedUser.getLastName()).isEqualTo("Doe");
    }
    @Test
    @DisplayName("Should preserve profile when all update fields are null")
    void test_06(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest(null, null, null);

        assertThatThrownBy(() -> userProfileService.updateProfile(savedUser.getId(), request))
                .isInstanceOf(UserProfileValidationException.class);;

        User unchangedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(unchangedUser.getDisplayName()).isEqualTo("John Doe");
        assertThat(unchangedUser.getFirstName()).isEqualTo("John");
        assertThat(unchangedUser.getLastName()).isEqualTo("Doe");
    }
    @Test
    @DisplayName("Should reject null profile update request")
    void test_07(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        assertThatThrownBy(() -> userProfileService.updateProfile(savedUser.getId(), null))
                .isInstanceOf(UserProfileValidationException.class);;

        User unchangedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(unchangedUser.getDisplayName()).isEqualTo("John Doe");
        assertThat(unchangedUser.getFirstName()).isEqualTo("John");
        assertThat(unchangedUser.getLastName()).isEqualTo("Doe");
    }
    @Test
    @DisplayName("Should update updatedAt without changing createdAt")
    void test_08(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        Instant originalCreatedAt = savedUser.getCreatedAt().truncatedTo(ChronoUnit.MICROS);
        Instant originalUpdatedAt = savedUser.getUpdatedAt().truncatedTo(ChronoUnit.MICROS);

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", null, null);

        userProfileService.updateProfile(savedUser.getId(), request);

        User updatedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(updatedUser.getCreatedAt()).isCloseTo(originalCreatedAt, within(1, ChronoUnit.MICROS));
        assertThat(updatedUser.getUpdatedAt()).isAfter(originalUpdatedAt);
    }
    @Test
    @DisplayName("Should increment version when profile is updated")
    void test_09(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        long originalVersion = savedUser.getVersion();

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", null, null);

        userProfileService.updateProfile(savedUser.getId(), request);

        User updatedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(updatedUser.getVersion()).isEqualTo(originalVersion + 1);
    }
    @Test
    @DisplayName("Should not update version when profile values remain unchanged")
    void test_10(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        long originalVersion = savedUser.getVersion();
        Instant originalUpdatedAt = savedUser.getUpdatedAt();

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("John Doe", null, null);

        userProfileService.updateProfile(savedUser.getId(), request);

        User unchangedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser.getId())
                .orElseThrow();

        assertThat(unchangedUser.getVersion()).isEqualTo(originalVersion);
        assertThat(unchangedUser.getUpdatedAt()).isCloseTo(originalUpdatedAt, within(1, ChronoUnit.MICROS));
    }
    @Test
    @DisplayName("Should not update profile when user is soft deleted")
    void test_11(){
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        savedUser.softDelete();
        userRepository.saveAndFlush(savedUser);

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", null, null);

        assertThatThrownBy(() -> userProfileService.updateProfile(savedUser.getId(), request))
                .isInstanceOf(IllegalArgumentException.class);

        User deletedUser = userRepository.findById(savedUser.getId())
                .orElseThrow();

        assertThat(deletedUser.getDeletedAt()).isNotNull();
        assertThat(deletedUser.getDisplayName()).isEqualTo("John Doe");
        assertThat(deletedUser.getFirstName()).isEqualTo("John");
        assertThat(deletedUser.getLastName()).isEqualTo("Doe");
    }
    @Test
    @DisplayName("Should allow user to retrieve their own profile")
    void test_12() {
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        UserResponse response = userProfileService.getProfile(savedUser.getId());

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo(savedUser.getId());
        assertThat(response.displayName()).isEqualTo("John Doe");
        assertThat(response.firstName()).isEqualTo("John");
        assertThat(response.lastName()).isEqualTo("Doe");
    }
    @Test
    @DisplayName("Should deny retrieving another user's profile")
    void test_13() {
        User user1 = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User user2 = new User(
                "Maria Silva",
                "Maria",
                "Silva",
                Clock.systemUTC()
        );

        User savedUser1 = userRepository.saveAndFlush(user1);
        User savedUser2 = userRepository.saveAndFlush(user2);

        authenticateAs(savedUser1.getId());

        assertThatThrownBy(() -> userProfileService.getProfile(savedUser2.getId()))
                .isInstanceOf(AccessDeniedException.class);
    }
    @Test
    @DisplayName("Should allow user to update their own profile")
    void test_14() {
        User user = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User savedUser = userRepository.saveAndFlush(user);

        authenticateAs(savedUser.getId());

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Jonathan Doe", "Jonathan", "James");

        UserResponse response =
                userProfileService.updateProfile(savedUser.getId(), request);

        assertThat(response.id()).isEqualTo(savedUser.getId());
        assertThat(response.displayName()).isEqualTo("Jonathan Doe");
        assertThat(response.firstName()).isEqualTo("Jonathan");
        assertThat(response.lastName()).isEqualTo("James");
    }
    @Test
    @DisplayName("Should deny updating another user's profile")
    void test_15() {
        User user1 = new User(
                "John Doe",
                "John",
                "Doe",
                Clock.systemUTC()
        );

        User user2 = new User(
                "Maria Silva",
                "Maria",
                "Silva",
                Clock.systemUTC()
        );

        User savedUser1 = userRepository.saveAndFlush(user1);
        User savedUser2 = userRepository.saveAndFlush(user2);

        authenticateAs(savedUser1.getId());

        UserProfileUpdateRequest request =
                new UserProfileUpdateRequest("Maria Updated", "Maria", "Updated");

        assertThatThrownBy(() ->
                userProfileService.updateProfile(savedUser2.getId(), request)
        ).isInstanceOf(AccessDeniedException.class);

        User unchangedUser = userRepository.findByIdAndDeletedAtIsNull(savedUser2.getId())
                .orElseThrow();

        assertThat(unchangedUser.getDisplayName()).isEqualTo("Maria Silva");
        assertThat(unchangedUser.getFirstName()).isEqualTo("Maria");
        assertThat(unchangedUser.getLastName()).isEqualTo("Silva");
    }
}
