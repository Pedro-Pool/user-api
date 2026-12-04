package com.user.identity.service;

import com.user.AbstractPostgresTest;
import com.user.identity.dto.user.UserRegistrationRequest;
import com.user.identity.repository.UserCredentialRepository;
import com.user.identity.repository.UserEmailRepository;
import com.user.identity.repository.UserRepository;
import com.user.identity.repository.EmailVerificationTokenRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@DisplayName("UserRegistrationService rollback integration tests")
class UserRegistrationServiceRollbackIntegrationTest extends AbstractPostgresTest {

    @Autowired
    private UserRegistrationService userRegistrationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserCredentialRepository userCredentialRepository;

    @Autowired
    private UserEmailRepository userEmailRepository;

    @Autowired
    private EmailVerificationTokenRepository tokenRepository;

    @MockitoBean
    private UserCredentialService userCredentialService;

    private String uniqueEmail() {
        return "rollback-" + UUID.randomUUID() + "@example.com";
    }

    @Test
    @DisplayName("Should rollback user creation when credential creation fails")
    void test_01() {
        String email = uniqueEmail();

        UserRegistrationRequest request = new UserRegistrationRequest(
                "Credential Failure User",
                "Credential",
                "Failure",
                email,
                "StrongPassword123!"
        );

        long usersBefore = userRepository.count();
        long credentialsBefore = userCredentialRepository.count();
        long emailsBefore = userEmailRepository.count();
        long tokensBefore = tokenRepository.count();

        doThrow(new IllegalStateException("Credential creation failed"))
                .when(userCredentialService)
                .createCredential(any(), any(String.class));

        assertThatThrownBy(() ->
                userRegistrationService.register(request)
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Credential creation failed");

        assertThat(userRepository.count())
                .isEqualTo(usersBefore);

        assertThat(userCredentialRepository.count())
                .isEqualTo(credentialsBefore);

        assertThat(userEmailRepository.count())
                .isEqualTo(emailsBefore);

        assertThat(tokenRepository.count())
                .isEqualTo(tokensBefore);
    }
}
