package com.ns.paymentsecurity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PaymentSecurityApplication {

	public static void main(String[] args) {
		SpringApplication.run(PaymentSecurityApplication.class, args);
	}

}
