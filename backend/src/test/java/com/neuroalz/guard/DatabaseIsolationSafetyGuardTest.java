package com.neuroalz.guard;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class DatabaseIsolationSafetyGuardTest {

    @Autowired
    private Environment environment;

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("Fail-fast guard rejects exact development database URL")
    void testRejectsDevelopmentDatabaseUrl() {
        String devUrl = "jdbc:mysql://localhost:3306/neuroalz_db";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            DatabaseIsolationSafetyGuard.validateDatasourceUrl(devUrl);
        });
        assertTrue(ex.getMessage().contains("CRITICAL SAFETY GUARD VIOLATION"),
            "Error message should clearly denote critical safety guard violation: " + ex.getMessage());
        assertTrue(ex.getMessage().contains("neuroalz_db"),
            "Error message should mention the prohibited database: " + ex.getMessage());
    }

    @Test
    @DisplayName("Fail-fast guard rejects development database URL with query parameters")
    void testRejectsDevelopmentDatabaseUrlWithParams() {
        String devUrl = "jdbc:mysql://localhost:3306/neuroalz_db?createDatabaseIfNotExist=true&useSSL=false";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            DatabaseIsolationSafetyGuard.validateDatasourceUrl(devUrl);
        });
        assertTrue(ex.getMessage().contains("CRITICAL SAFETY GUARD VIOLATION"));
    }

    @Test
    @DisplayName("Fail-fast guard rejects development database URL with IP address")
    void testRejectsDevelopmentDatabaseUrlWithIp() {
        String devUrl = "jdbc:mysql://127.0.0.1:3306/neuroalz_db";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            DatabaseIsolationSafetyGuard.validateDatasourceUrl(devUrl);
        });
        assertTrue(ex.getMessage().contains("CRITICAL SAFETY GUARD VIOLATION"));
    }

    @Test
    @DisplayName("Fail-fast guard rejects unapproved non-test databases")
    void testRejectsUnapprovedDatabase() {
        String unapprovedUrl = "jdbc:mysql://localhost:3306/production_clinical_db";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            DatabaseIsolationSafetyGuard.validateDatasourceUrl(unapprovedUrl);
        });
        assertTrue(ex.getMessage().contains("not an approved test database"));
    }

    @Test
    @DisplayName("Fail-fast guard rejects null and empty URLs")
    void testRejectsNullOrEmptyUrl() {
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationSafetyGuard.validateDatasourceUrl(null));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationSafetyGuard.validateDatasourceUrl("   "));
    }

    @Test
    @DisplayName("Fail-fast guard allows dedicated test database URL")
    void testAllowsDedicatedTestDatabase() {
        String testUrl = "jdbc:mysql://localhost:3306/neuroalz_test_db?createDatabaseIfNotExist=true";
        assertDoesNotThrow(() -> DatabaseIsolationSafetyGuard.validateDatasourceUrl(testUrl));
    }

    @Test
    @DisplayName("Sanitization properly masks password parameters without leaking secrets")
    void testSanitizesPasswords() {
        String sensitiveUrl = "jdbc:mysql://localhost:3306/neuroalz_test_db?user=root&password=SuperSecretPassword123";
        String sanitized = DatabaseIsolationSafetyGuard.sanitizeUrl(sensitiveUrl);
        assertFalse(sanitized.contains("SuperSecretPassword123"), "Sanitized URL must not contain plaintext password");
        assertTrue(sanitized.contains("password=*****"), "Password parameter should be masked");
    }

    @Test
    @DisplayName("Active test context must be exclusively connected to neuroalz_test_db")
    void testActiveContextUsesDedicatedTestDatabase() {
        String configuredUrl = environment.getProperty("spring.datasource.url");
        assertNotNull(configuredUrl, "spring.datasource.url must be configured");

        String lowerUrl = configuredUrl.toLowerCase();
        assertTrue(lowerUrl.contains("neuroalz_test_db"),
            "Active test environment must use neuroalz_test_db, but got: " + DatabaseIsolationSafetyGuard.sanitizeUrl(configuredUrl));
        assertFalse(lowerUrl.contains("/neuroalz_db?") || lowerUrl.endsWith("/neuroalz_db"),
            "Active test environment must NOT use neuroalz_db: " + DatabaseIsolationSafetyGuard.sanitizeUrl(configuredUrl));

        System.out.println("[TEST VERIFICATION] Effective test datasource URL: " +
            DatabaseIsolationSafetyGuard.sanitizeUrl(configuredUrl));
    }
}
