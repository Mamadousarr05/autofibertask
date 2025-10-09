package com.sonatel.autofibertask;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class AutoFiberTaskApplication {

	public static void main(String[] args) {
		SpringApplication.run(AutoFiberTaskApplication.class, args);
	}

}
