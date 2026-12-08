package com.neuroalz.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseMigrationRunner {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void migrate() {
        try {
            jdbcTemplate.execute("ALTER TABLE conversation_memories MODIFY family_member_id BIGINT NULL");
            System.out.println("Successfully altered family_member_id to be nullable");
        } catch (Exception e) {
            System.err.println("Migration warning (might already be nullable): " + e.getMessage());
        }
    }
}
