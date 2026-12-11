package com.example.ragpipeline.knowledge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class DatabaseIngestion implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DatabaseIngestion.class);

    private final JdbcClient jdbcClient;

    public DatabaseIngestion(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        jdbcClient.sql("REFRESH MATERIALIZED VIEW CONCURRENTLY database_knowledge").update();
        LOG.info("Refreshed PostgreSQL knowledge from announcements, release_notes, and faqs");
    }
}
