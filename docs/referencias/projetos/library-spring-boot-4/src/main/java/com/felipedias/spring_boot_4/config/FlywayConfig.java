package com.felipedias.spring_boot_4.config;

import org.flywaydb.core.Flyway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FlywayConfig {

    @Bean(initMethod = "migrate")
    public Flyway flyway() {
        return Flyway.configure()
                .dataSource(
                        "jdbc:h2:mem:spring-boot-4-library;DB_CLOSE_DELAY=-1;MODE=MySQL",
                        "sa",
                        "password"
                )
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
    }
}