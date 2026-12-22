package com.kds.minibank;

import java.time.ZoneOffset;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class MinibankApplication {

	static {
		// Driver PostgreSQL gui mui gio mac dinh cua JVM len server. Tren Windows o Viet Nam, gia tri do la
		// "Asia/Saigon" (ten cu) va PostgreSQL 17 tu choi ket noi. Dung UTC cho moi may (BR-18).
		// Dat trong khoi static, khong dat trong main(), de @SpringBootTest cung ap dung.
		TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.UTC));
	}

	public static void main(String[] args) {
		SpringApplication.run(MinibankApplication.class, args);
	}

}
