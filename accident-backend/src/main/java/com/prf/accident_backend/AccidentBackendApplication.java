package com.prf.accident_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

import com.prf.accident_backend.client.AccidentClient;

@SpringBootApplication
@EnableFeignClients(clients = AccidentClient.class)
public class AccidentBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccidentBackendApplication.class, args);
	}

}
