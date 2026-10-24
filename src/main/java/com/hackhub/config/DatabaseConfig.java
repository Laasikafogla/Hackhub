package com.hackhub.config;

import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;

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

            // Extract protocol (e.g. postgresql:// or postgres://)
            int schemeIndex = url.indexOf("://");
            if (schemeIndex != -1) {
                String rest = url.substring(schemeIndex + 3);

                // Split off query string (?...)
                int queryIndex = rest.indexOf('?');
                if (queryIndex != -1) {
                    query = rest.substring(queryIndex + 1);
                    rest = rest.substring(0, queryIndex);
                }

                // Split off database path (/...)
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

                // Inside authority: [userInfo@]host[:port]
                // The userInfo is separated from host by the LAST '@'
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

                // Inside hostPort: host[:port]
                int colon = hostPort.lastIndexOf(':');
                if (colon != -1) {
                    host = hostPort.substring(0, colon);
                    port = hostPort.substring(colon + 1);
                } else {
                    host = hostPort;
                    port = "5432";
                }
            } else {
                // Raw non-standard URL
                ds.setJdbcUrl(url.startsWith("jdbc:") ? url : "jdbc:" + url);
            }
        }

        // Fallbacks if not parsed from URL
        if (host == null || host.isBlank()) {
            host = env.getProperty("DB_HOST", "localhost");
        }
        if (port == null || port.isBlank()) {
            port = env.getProperty("DB_PORT", "5432");
        }
        if (dbName == null || dbName.isBlank()) {
            dbName = env.getProperty("DB_NAME", "postgres");
        }

        // Strip literal brackets if user accidentally left [password]
        if (parsedPass != null && parsedPass.startsWith("[") && parsedPass.endsWith("]")) {
            parsedPass = parsedPass.substring(1, parsedPass.length() - 1);
        }

        // Environment overrides
        String envUser = env.getProperty("SPRING_DATASOURCE_USERNAME");
        if (envUser == null || envUser.isBlank()) {
            envUser = env.getProperty("DB_USER");
        }

        String envPass = env.getProperty("SPRING_DATASOURCE_PASSWORD");
        if (envPass == null || envPass.isBlank()) {
            envPass = env.getProperty("DB_PASSWORD");
        }

        // Determine final username: prioritize URL user if present, else env override
        String finalUser = (parsedUser != null && !parsedUser.isBlank()) ? parsedUser : envUser;
        String finalPass = (parsedPass != null && !parsedPass.isBlank()) ? parsedPass : envPass;

        // If explicit non-default env override provided, allow it to override
        if (envUser != null && !envUser.isBlank() && !"postgres".equals(envUser)) {
            finalUser = envUser;
        }
        if (envPass != null && !envPass.isBlank()) {
            finalPass = envPass;
        }

        // Supabase pooler validation warning
        if (host != null && host.contains("pooler.supabase.com") && "postgres".equals(finalUser)) {
            log.warn("===============================================================================");
            log.warn("WARNING: Connecting to Supabase Pooler with username 'postgres'.");
            log.warn("Supabase poolers (port 6543 / 5432) require username in format 'postgres.<project-ref>'");
            log.warn("Example: postgres.svabjhntiuwvpzqixvsb. Using plain 'postgres' will fail authentication!");
            log.warn("===============================================================================");
        }

        // Construct clean JDBC URL
        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
                .append(host)
                .append(":")
                .append(port)
                .append("/")
                .append(dbName);

        boolean isPooler = "6543".equals(port) || (host != null && host.contains("pooler.supabase.com"));

        jdbcUrl.append("?sslmode=require");
        if (isPooler) {
            // Transaction pooler (PgBouncer) requires disabled prepared statement caching
            jdbcUrl.append("&prepareThreshold=0");
        }

        if (query != null && !query.isBlank()) {
            String[] params = query.split("&");
            for (String p : params) {
                if (!p.startsWith("sslmode=") && !p.startsWith("prepareThreshold=")) {
                    jdbcUrl.append("&").append(p);
                }
            }
        }

        ds.setJdbcUrl(jdbcUrl.toString());
        if (finalUser != null && !finalUser.isBlank()) {
            ds.setUsername(finalUser.trim());
        }
        if (finalPass != null && !finalPass.isBlank()) {
            ds.setPassword(finalPass.trim());
        }

        ds.setDriverClassName("org.postgresql.Driver");

        log.info("Configured PostgreSQL connection -> host: {}, port: {}, database: {}, username: '{}' (password length: {})",
                host, port, dbName, finalUser, (finalPass != null ? finalPass.length() : 0));

        return ds;
    }
}
