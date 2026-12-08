package com.neuroalz.guard;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

import java.util.regex.Pattern;

/**
 * Safety guard to strictly enforce test database isolation.
 * Automatically halts any test execution if the configured datasource points to
 * the production/development database (neuroalz_db) or any non-isolated database.
 */
public class DatabaseIsolationSafetyGuard implements 
        ApplicationContextInitializer<ConfigurableApplicationContext>,
        TestExecutionListener {

    public static final String DEV_DB_NAME = "neuroalz_db";
    public static final String TEST_DB_NAME = "neuroalz_test_db";

    /**
     * Sanitizes a JDBC URL by masking any embedded passwords or user credentials.
     *
     * @param url the raw JDBC URL
     * @return sanitized URL safe for logging
     */
    public static String sanitizeUrl(String url) {
        if (url == null) {
            return "<null>";
        }
        String sanitized = url.replaceAll("(?i)(password=)[^&;]*", "$1*****");
        sanitized = sanitized.replaceAll("://[^:@]+:[^@]+@", "://***:***@");
        return sanitized;
    }

    /**
     * Validates that the JDBC URL exclusively targets the designated test database.
     * Throws an {@link IllegalStateException} immediately if targeting the development database
     * or any unapproved database.
     *
     * @param url the JDBC URL to validate
     */
    public static void validateDatasourceUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalStateException(
                "[DATABASE ISOLATION GUARD] FAIL-FAST: No datasource URL configured for test execution. " +
                "Tests must explicitly target an isolated test database ('" + TEST_DB_NAME + "')."
            );
        }

        String lowerUrl = url.toLowerCase().trim();
        String sanitized = sanitizeUrl(url);

        // Strict rejection for the development database: neuroalz_db
        // Matches /neuroalz_db as the catalog name before query parameters or end-of-string
        Pattern devDbPattern = Pattern.compile("/" + Pattern.quote(DEV_DB_NAME) + "(\\?|/|$)");
        if (devDbPattern.matcher(lowerUrl).find() || lowerUrl.contains("/" + DEV_DB_NAME + "?") || lowerUrl.endsWith("/" + DEV_DB_NAME)) {
            throw new IllegalStateException(
                "[CRITICAL SAFETY GUARD VIOLATION] Test execution aborted! " +
                "Datasource URL points to runtime development database [" + sanitized + "]. " +
                "Automated tests are strictly prohibited from connecting to '" + DEV_DB_NAME + "' " +
                "to protect existing patient and caregiver data from deletion. " +
                "Tests must run against '" + TEST_DB_NAME + "'."
            );
        }

        // Validate that the target catalog is an approved test database
        boolean isApprovedTestDb = lowerUrl.contains("/" + TEST_DB_NAME.toLowerCase())
                                || lowerUrl.contains(":h2:mem:")
                                || lowerUrl.contains("_test_db");

        if (!isApprovedTestDb) {
            throw new IllegalStateException(
                "[DATABASE ISOLATION GUARD] FAIL-FAST: Datasource URL [" + sanitized + "] " +
                "is not an approved test database. Tests must run exclusively against '" + TEST_DB_NAME + "'."
            );
        }

        System.out.println("[DATABASE ISOLATION GUARD] Verified safe test datasource URL: " + sanitized);
    }

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        String url = applicationContext.getEnvironment().getProperty("spring.datasource.url");
        if (url != null) {
            validateDatasourceUrl(url);
        }
    }

    @Override
    public void prepareTestInstance(TestContext testContext) {
        if (testContext.getApplicationContext().getEnvironment().containsProperty("spring.datasource.url")) {
            String url = testContext.getApplicationContext().getEnvironment().getProperty("spring.datasource.url");
            if (url != null) {
                validateDatasourceUrl(url);
            }
        }
    }

    @Override
    public void beforeTestMethod(TestContext testContext) {
        if (testContext.getApplicationContext().getEnvironment().containsProperty("spring.datasource.url")) {
            String url = testContext.getApplicationContext().getEnvironment().getProperty("spring.datasource.url");
            if (url != null) {
                validateDatasourceUrl(url);
            }
        }
    }
}
