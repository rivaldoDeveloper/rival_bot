package com.rivalbot.config_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

@EnableConfigServer
@SpringBootApplication
public class ConfigApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(ConfigApiApplication.class, args);
	}

}
