package com.example.caltrack;

import com.example.caltrack.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthFlowTest extends AbstractIntegrationTest {

    @Test
    void registerVerifyAndLoginByUsernameAndByEmail() throws Exception {
        String username = newUsername();
        String email = username + "@example.com";

        requestOtp(username, email, PASSWORD).andExpect(status().isOk());
        verifyOtp(email, pendingOtp(email))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username));

        login(username, PASSWORD).andExpect(status().isOk()).andExpect(jsonPath("$.jwt").isNotEmpty());
        login(email, PASSWORD).andExpect(status().isOk()).andExpect(jsonPath("$.jwt").isNotEmpty());
        login(username, "wrong-password").andExpect(status().isUnauthorized());
    }

    @Test
    void userIsNotCreatedUntilTheOtpIsVerified() throws Exception {
        String username = newUsername();

        requestOtp(username, username + "@example.com", PASSWORD).andExpect(status().isOk());

        login(username, PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongOtpLocksTheRegistrationAfterFiveAttempts() throws Exception {
        String username = newUsername();
        String email = username + "@example.com";

        requestOtp(username, email, PASSWORD).andExpect(status().isOk());
        String realOtp = pendingOtp(email);
        String wrongOtp = realOtp.equals("000000") ? "111111" : "000000";

        for (int attempt = 1; attempt <= 5; attempt++) {
            verifyOtp(email, wrongOtp).andExpect(status().isBadRequest());
        }

        // The sixth attempt is blocked even with the correct code
        verifyOtp(email, realOtp).andExpect(status().isTooManyRequests());

        // ...and the registration was thrown away, so the user cannot log in
        login(username, PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void secondOtpRequestInsideTheCooldownIsRejected() throws Exception {
        String username = newUsername();
        String email = username + "@example.com";

        requestOtp(username, email, PASSWORD).andExpect(status().isOk());
        requestOtp(username, email, PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void duplicateUsernameIsRejected() throws Exception {
        String username = newUsername();
        registerAndLogin(username);

        requestOtp(username, "someone.else@example.com", PASSWORD).andExpect(status().isConflict());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String username = newUsername();
        registerAndLogin(username);

        requestOtp(newUsername(), username + "@example.com", PASSWORD).andExpect(status().isConflict());
    }

    @Test
    void invalidUsernamesAreRejected() throws Exception {
        for (String bad : new String[]{"Bad@Name", "Danny", "ab", "has space"}) {
            requestOtp(bad, "valid@example.com", PASSWORD).andExpect(status().isBadRequest());
        }
    }

    @Test
    void tooShortPasswordIsRejected() throws Exception {
        String username = newUsername();

        requestOtp(username, username + "@example.com", "short").andExpect(status().isBadRequest());
    }

    @Test
    void repeatedFailedLoginsAreThrottled() throws Exception {
        String username = newUsername();
        registerAndLogin(username);

        for (int attempt = 1; attempt <= 5; attempt++) {
            login(username, "wrong-password").andExpect(status().isUnauthorized());
        }

        // Locked out: even the correct password is refused for a while
        login(username, PASSWORD).andExpect(status().isTooManyRequests());
    }
}