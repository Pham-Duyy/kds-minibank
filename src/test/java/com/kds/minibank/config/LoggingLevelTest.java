package com.kds.minibank.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.Environment;

/** Muc log trong application.yml theo tung profile (SRS muc 3.5). */
class LoggingLevelTest {

    private static final String APP = "logging.level.com.kds.minibank";
    private static final String SQL = "logging.level.org.hibernate.SQL";
    private static final String ROOT = "logging.level.root";

    @Test
    void dev_logsDetails() {
        run("dev", environment -> {
            assertThat(environment.getProperty(APP)).isEqualTo("DEBUG");
            assertThat(environment.getProperty(SQL)).isEqualTo("DEBUG");
        });
    }

    @Test
    void prod_logsAtInfo() {
        run("prod", environment -> {
            assertThat(environment.getProperty(ROOT)).isEqualTo("INFO");
            assertThat(environment.getProperty(APP)).isNull();
            assertThat(environment.getProperty(SQL)).isNull();
        });
    }

    /** Khong dat gi: Spring Boot mac dinh la INFO. */
    @Test
    void withoutProfile_nothingIsMoreDetailedThanInfo() {
        run("", environment -> {
            assertThat(environment.getProperty(ROOT)).isNull();
            assertThat(environment.getProperty(APP)).isNull();
            assertThat(environment.getProperty(SQL)).isNull();
        });
    }

    /** Tham so SQL gom ma bam mat khau va thong tin khach hang. */
    @ParameterizedTest
    @ValueSource(strings = {"dev", "prod", ""})
    void sqlParametersAreNeverLogged(String profile) {
        run(profile, environment -> {
            for (String logger : new String[] {"org.hibernate", "org.hibernate.orm", "org.hibernate.orm.jdbc",
                    "org.hibernate.orm.jdbc.bind", "org.hibernate.type"}) {
                assertThat(environment.getProperty("logging.level." + logger)).as(logger).isNull();
            }
        });
    }

    private static void run(String profile, Consumer<Environment> check) {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=" + profile)
                .run(context -> check.accept(context.getEnvironment()));
    }
}
