package com.hackhub.config;

import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URI;

@Configuration
@Profile("prod")
public class DatabaseConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConfig.class);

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
            // If it's a URI format like postgresql://user:pass@host:port/db
            if (cleanUrl.startsWith("postgres://") || cleanUrl.startsWith("postgresql://")) {
                try {
                    String toParse = cleanUrl.replaceFirst("^postgres://", "postgresql://");
                    URI uri = new URI(toParse);
                    String host = uri.getHost();
                    int port = uri.getPort() == -1 ? 5432 : uri.getPort();
                    String path = uri.getPath();
                    if (path != null && path.startsWith("/")) {
                        path = path.substring(1);
                    }
                    String query = uri.getQuery();
                    String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + (path != null && !path.isBlank() ? path : "postgres");
                    if (query != null && !query.isBlank()) {
                        jdbcUrl += "?" + query;
                    } else {
                        jdbcUrl += "?sslmode=require";
                    }

                    ds.setJdbcUrl(jdbcUrl);

                    String userInfo = uri.getUserInfo();
                    if (userInfo != null && userInfo.contains(":")) {
                        String[] parts = userInfo.split(":", 2);
                        ds.setUsername(parts[0]);
                        ds.setPassword(parts[1]);
                    }
                    log.info("Auto-configured PostgreSQL DataSource for host: {}, port: {}", host, port);
                } catch (Exception e) {
                    log.warn("Could not parse URI format ({}), falling back to direct URL: {}", cleanUrl, e.getMessage());
                    ds.setJdbcUrl(cleanUrl.startsWith("jdbc:") ? cleanUrl : "jdbc:" + cleanUrl);
                }
            } else {
                ds.setJdbcUrl(cleanUrl);
            }
        } else {
            String host = env.getProperty("DB_HOST", "localhost");
            String port = env.getProperty("DB_PORT", "5432");
            String dbName = env.getProperty("DB_NAME", "hackhub");
            ds.setJdbcUrl("jdbc:postgresql://" + host + ":" + port + "/" + dbName);
            log.info("Falling back to host: {}, port: {}", host, port);
        }

        // Explicit username/password override if provided
        String user = env.getProperty("SPRING_DATASOURCE_USERNAME");
        if (user == null || user.isBlank()) {
            user = env.getProperty("DB_USER");
        }
        if (user != null && !user.isBlank()) {
            ds.setUsername(user.trim());
        }

        String pass = env.getProperty("SPRING_DATASOURCE_PASSWORD");
        if (pass == null || pass.isBlank()) {
            pass = env.getProperty("DB_PASSWORD");
        }
        if (pass != null && !pass.isBlank()) {
            ds.setPassword(pass.trim());
        }

        ds.setDriverClassName("org.postgresql.Driver");
        return ds;
    }
}
