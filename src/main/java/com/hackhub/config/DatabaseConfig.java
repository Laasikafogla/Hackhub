package com.hackhub.config;

import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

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

        String parsedUser = null;
        String parsedPass = null;
        String host = null;
        String port = null;
        String dbName = null;
        String query = null;

        if (dbUrl != null && !dbUrl.isBlank()) {
            String url = dbUrl.trim();
            if (url.startsWith("jdbc:")) {
                url = url.substring(5);
            }

            int schemeIndex = url.indexOf("://");
            if (schemeIndex != -1) {
                String rest = url.substring(schemeIndex + 3);

                int queryIndex = rest.indexOf('?');
                if (queryIndex != -1) {
                    query = rest.substring(queryIndex + 1);
                    rest = rest.substring(0, queryIndex);
                }

                int slashIndex = rest.indexOf('/');
                String authority;
                if (slashIndex != -1) {
                    authority = rest.substring(0, slashIndex);
                    String path = rest.substring(slashIndex + 1);
                    if (!path.isBlank()) {
                        dbName = path;
                    }
                } else {
                    authority = rest;
                }

                int lastAt = authority.lastIndexOf('@');
                String hostPort;
                if (lastAt != -1) {
                    String userInfo = authority.substring(0, lastAt);
                    hostPort = authority.substring(lastAt + 1);
                    int colon = userInfo.indexOf(':');
                    if (colon != -1) {
                        parsedUser = userInfo.substring(0, colon);
                        parsedPass = userInfo.substring(colon + 1);
                    } else {
                        parsedUser = userInfo;
                    }
                } else {
                    hostPort = authority;
                }

                int colon = hostPort.lastIndexOf(':');
                if (colon != -1) {
                    host = hostPort.substring(0, colon);
                    port = hostPort.substring(colon + 1);
                } else {
                    host = hostPort;
                    port = "5432";
                }
            } else {
                ds.setJdbcUrl(url.startsWith("jdbc:") ? url : "jdbc:" + url);
            }
        }

        if (host == null || host.isBlank()) {
            host = env.getProperty("DB_HOST", "localhost");
        }
        if (port == null || port.isBlank()) {
            port = env.getProperty("DB_PORT", "5432");
        }
        if (dbName == null || dbName.isBlank()) {
            dbName = env.getProperty("DB_NAME", "postgres");
        }

        // Strip literal brackets if present (e.g. [my-password])
        if (parsedPass != null && parsedPass.startsWith("[") && parsedPass.endsWith("]")) {
            parsedPass = parsedPass.substring(1, parsedPass.length() - 1);
        }

        String envUser = env.getProperty("SPRING_DATASOURCE_USERNAME");
        if (envUser == null || envUser.isBlank()) {
            envUser = env.getProperty("DB_USER");
        }

        String envPass = env.getProperty("SPRING_DATASOURCE_PASSWORD");
        if (envPass == null || envPass.isBlank()) {
            envPass = env.getProperty("DB_PASSWORD");
        }

        String finalUser = (parsedUser != null && !parsedUser.isBlank()) ? parsedUser : envUser;
        String finalPass = (parsedPass != null && !parsedPass.isBlank()) ? parsedPass : envPass;

        if (envUser != null && !envUser.isBlank() && !"postgres".equals(envUser)) {
            finalUser = envUser;
        }
        if (envPass != null && !envPass.isBlank()) {
            finalPass = envPass;
        }

        // Auto-fix for Supabase pooler: if username is missing the tenant ref, auto-append it!
        boolean isSupabasePooler = host != null && host.contains("pooler.supabase.com");
        if (isSupabasePooler && finalUser != null && !finalUser.contains(".")) {
            String projectRef = env.getProperty("SUPABASE_PROJECT_REF", "svabjhntiuwvpzqixvsb");
            log.info("Auto-appending Supabase project ref '{}' to username '{}' -> '{}.{}'", projectRef, finalUser, finalUser, projectRef);
            finalUser = finalUser + "." + projectRef;
        }

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
                .append(host)
                .append(":")
                .append(port)
                .append("/")
                .append(dbName)
                .append("?sslmode=require");

        if ("6543".equals(port) || isSupabasePooler) {
            jdbcUrl.append("&prepareThreshold=0");
        }

        if (query != null && !query.isBlank()) {
            String[] params = query.split("&");
            for (String p : params) {
                if (!p.startsWith("sslmode=") && !p.startsWith("prepareThreshold=") && !p.startsWith("user=") && !p.startsWith("password=")) {
                    jdbcUrl.append("&").append(p);
                }
            }
        }

        // Also append credentials directly into JDBC URL to prevent any driver/HikariCP mismatch
        if (finalUser != null && !finalUser.isBlank()) {
            jdbcUrl.append("&user=").append(URLEncoder.encode(finalUser.trim(), StandardCharsets.UTF_8));
            ds.setUsername(finalUser.trim());
        }
        if (finalPass != null && !finalPass.isBlank()) {
            jdbcUrl.append("&password=").append(URLEncoder.encode(finalPass.trim(), StandardCharsets.UTF_8));
            ds.setPassword(finalPass.trim());
        }

        ds.setJdbcUrl(jdbcUrl.toString());
        ds.setDriverClassName("org.postgresql.Driver");

        log.info("Configured PostgreSQL connection -> host: {}, port: {}, database: {}, username: '{}' (password length: {})",
                host, port, dbName, finalUser, (finalPass != null ? finalPass.length() : 0));

        return ds;
    }
}
