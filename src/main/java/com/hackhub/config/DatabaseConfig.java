package com.hackhub.config;

import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Configuration
@Profile("prod")
public class DatabaseConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConfig.class);

    // Robust pattern for postgresql://[user]:[password]@[host]:[port]/[database]
    // Tolerates special characters in passwords without strict URI parsing exceptions
    private static final Pattern URI_PATTERN = Pattern.compile(
            "^(?:postgres|postgresql|jdbc:postgresql)://(?:([^:@]+)(?::([^@]*))?@)?([^:/]+)(?::(\\d+))?(?:/([^?#]*))?(?:\\?(.*))?$"
    );

    @Bean
    public DataSource dataSource(Environment env) {
        String dbUrl = env.getProperty("SPRING_DATASOURCE_URL");
        if (dbUrl == null || dbUrl.isBlank()) {
            dbUrl = env.getProperty("DATABASE_URL");
        }
        if (dbUrl == null || dbUrl.isBlank()) {
            dbUrl = env.getProperty("JDBC_DATABASE_URL");
        }

        HikariDataSource ds = new HikariDataSource();

        if (dbUrl != null && !dbUrl.isBlank()) {
            String cleanUrl = dbUrl.trim();
            Matcher matcher = URI_PATTERN.matcher(cleanUrl);

            if (matcher.matches()) {
                String user = matcher.group(1);
                String pass = matcher.group(2);
                String host = matcher.group(3);
                String port = matcher.group(4);
                String dbName = matcher.group(5);
                String query = matcher.group(6);

                if (port == null || port.isBlank()) {
                    port = "5432";
                }
                if (dbName == null || dbName.isBlank()) {
                    dbName = "postgres";
                }

                // If user accidentally included literal brackets like [mypassword], strip them safely
                if (pass != null && pass.startsWith("[") && pass.endsWith("]")) {
                    pass = pass.substring(1, pass.length() - 1);
                }

                String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + dbName;
                if (query != null && !query.isBlank()) {
                    jdbcUrl += "?" + query;
                } else {
                    jdbcUrl += "?sslmode=require";
                }

                ds.setJdbcUrl(jdbcUrl);
                if (user != null && !user.isBlank()) {
                    ds.setUsername(user.trim());
                }
                if (pass != null && !pass.isBlank()) {
                    ds.setPassword(pass.trim());
                }
                log.info("Robustly configured PostgreSQL for host: {}, port: {}, database: {}, user: {}", host, port, dbName, user);
            } else {
                ds.setJdbcUrl(cleanUrl.startsWith("jdbc:") ? cleanUrl : "jdbc:" + cleanUrl);
                log.info("Using raw JDBC URL: {}", ds.getJdbcUrl());
            }
        } else {
            String host = env.getProperty("DB_HOST", "localhost");
            String port = env.getProperty("DB_PORT", "5432");
            String dbName = env.getProperty("DB_NAME", "hackhub");
            ds.setJdbcUrl("jdbc:postgresql://" + host + ":" + port + "/" + dbName);
            log.info("Falling back to host: {}, port: {}", host, port);
        }

        // Explicit username/password override if provided separately
        String overrideUser = env.getProperty("SPRING_DATASOURCE_USERNAME");
        if (overrideUser != null && !overrideUser.isBlank()) {
            ds.setUsername(overrideUser.trim());
        }

        String overridePass = env.getProperty("SPRING_DATASOURCE_PASSWORD");
        if (overridePass != null && !overridePass.isBlank()) {
            ds.setPassword(overridePass.trim());
        }

        ds.setDriverClassName("org.postgresql.Driver");
        return ds;
    }
}
