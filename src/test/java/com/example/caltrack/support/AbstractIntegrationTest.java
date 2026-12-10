package com.example.caltrack.support;

import com.example.caltrack.services.EmailService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.TimeZone;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Starts the whole application against a real Postgres and Redis (Testcontainers).
 * Docker Desktop must be running. The containers are shared by all test classes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    static {
        // Windows JVMs report India's zone under the legacy name "Asia/Calcutta". The JDBC driver sends the
        // JVM zone to Postgres, and the postgres:17 image (Debian 13) no longer knows that legacy name, so the
        // connection is refused. Running the tests in UTC avoids it. This must run before the Spring context starts.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    protected static final String PASSWORD = "Password123";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected StringRedisTemplate redis;

    // The real EmailService would try to reach an SMTP server. The OTP is read from Redis instead.
    @MockitoBean
    protected EmailService emailService;

    /** Rate limits, OTPs and caches live in Redis, so start every test from an empty Redis. */
    @BeforeEach
    void flushRedis() {
        redis.execute((RedisCallback<Object>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
    }

    // ---------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------

    protected String newUsername() {
        return "user" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    protected ResultActions requestOtp(String username, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register/request-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"%s","email":"%s","password":"%s"}
                        """.formatted(username, email, password)));
    }

    protected ResultActions verifyOtp(String email, String otp) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","otp":"%s"}
                        """.formatted(email, otp)));
    }

    protected ResultActions login(String identifier, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"identifier":"%s","password":"%s"}
                        """.formatted(identifier, password)));
    }

    /** The OTP is stored inside the pending registration in Redis, so tests can read it from there. */
    protected String pendingOtp(String email) {
        String pending = redis.opsForValue().get("reg:" + email);
        if (pending == null) {
            throw new IllegalStateException("No pending registration for " + email);
        }
        Matcher matcher = Pattern.compile("\"otp\":\"(\\d{6})\"").matcher(pending);
        if (!matcher.find()) {
            throw new IllegalStateException("No OTP found in pending registration for " + email);
        }
        return matcher.group(1);
    }

    /** Runs the real flow: request OTP, verify it, log in. Returns the JWT. */
    protected String registerAndLogin(String username) throws Exception {
        String email = username + "@example.com";

        requestOtp(username, email, PASSWORD).andExpect(status().isOk());
        verifyOtp(email, pendingOtp(email)).andExpect(status().isCreated());

        MvcResult result = login(username, PASSWORD).andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.jwt");
    }
}