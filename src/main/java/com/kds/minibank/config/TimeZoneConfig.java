package com.kds.minibank.config;

import java.time.ZoneOffset;
import java.util.TimeZone;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Driver PostgreSQL gui mui gio mac dinh cua JVM len server. Tren Windows o Viet Nam, gia tri do la
 * "Asia/Saigon" (ten cu) va PostgreSQL 17 tu choi ket noi. Dung UTC cho moi may (BR-18).
 */
@Configuration
public class TimeZoneConfig {

    /** BeanFactoryPostProcessor chay truoc khi tao DataSource, ca khi chay ung dung lan khi chay test. */
    @Bean
    static BeanFactoryPostProcessor utcDefaultTimeZone() {
        return beanFactory -> TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.UTC));
    }
}
