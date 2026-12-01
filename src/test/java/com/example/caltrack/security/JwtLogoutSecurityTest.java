package com.example.caltrack.security;

import com.example.caltrack.exception.UserNotFoundException;
import com.example.caltrack.services.AuthService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class JwtLogoutSecurityTest {

    private JwtService jwtService;
    private Map<String, String> redisStore;
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", "0123456789abcdef0123456789abcdef0123456789abcdef");

        redisStore = new HashMap<>();
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = (ValueOperations<String, String>) Proxy.newProxyInstance(
                ValueOperations.class.getClassLoader(),
                new Class<?>[]{ValueOperations.class},
                (proxy, method, args) -> {
                    if ("set".equals(method.getName()) && args != null && args.length >= 2) {
                        redisStore.put((String) args[0], (String) args[1]);
                        return null;
                    }
                    return null;
                }
        );

        redisTemplate = new StringRedisTemplate() {
            @Override
            public ValueOperations<String, String> opsForValue() {
                return valueOps;
            }

            @Override
            public Boolean hasKey(String key) {
                return redisStore.containsKey(key);
            }
        };
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void logoutBlacklistsValidBearerTokenInRedis() {
        AuthService authService = new AuthService(null, jwtService, null, null, redisTemplate);
        UserDetails user = User.withUsername("alice").password("secret").roles("USER").build();
        String token = jwtService.generateJwtToken(user);

        authService.logout("Bearer " + token);

        assertEquals("revoked", redisStore.get("blacklist:" + token));
    }

    @Test
    void filterRejectsBlacklistedToken() throws Exception {
        UserDetails user = User.withUsername("alice").password("secret").roles("USER").build();
        String token = jwtService.generateJwtToken(user);
        redisStore.put("blacklist:" + token, "revoked");

        AtomicBoolean userLookupCalled = new AtomicBoolean(false);
        CustomUserDetailsService userDetailsService = new CustomUserDetailsService(null) {
            @Override
            public UserDetails loadUserByUsername(String username) {
                userLookupCalled.set(true);
                return user;
            }
        };

        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtService, userDetailsService, redisTemplate);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/profile");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();

        jwtFilter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertFalse(userLookupCalled.get());
    }

    @Test
    void filterContinuesGracefullyWhenDeletedUserTokenHitsLogout() throws Exception {
        UserDetails user = User.withUsername("deletedUser").password("secret").roles("USER").build();
        String token = jwtService.generateJwtToken(user);

        CustomUserDetailsService userDetailsService = new CustomUserDetailsService(null) {
            @Override
            public UserDetails loadUserByUsername(String username) {
                throw new UserNotFoundException("User not found");
            }
        };

        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtService, userDetailsService, redisTemplate);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/logout");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chainCalled.set(true);

        assertDoesNotThrow(() -> jwtFilter.doFilter(request, response, chain));
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(chainCalled.get());
    }
}
