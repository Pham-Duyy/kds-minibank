package com.kds.minibank;

import com.kds.minibank.config.AdminPasswordResetRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class MinibankApplication {

	public static void main(String[] args) {
		if (AdminPasswordResetRunner.isRequested(args)) {
			System.exit(AdminPasswordResetRunner.run(args));
		}
		SpringApplication.run(MinibankApplication.class, args);
	}

}
