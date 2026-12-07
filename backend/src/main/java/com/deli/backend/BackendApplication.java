package com.deli.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.deli.backend.config.ProfileGuard;

@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		application().run(args);
	}

	/** The application as {@code main} runs it: with {@link ProfileGuard}, so no profile (or two) stops startup. */
	static SpringApplication application() {
		SpringApplication application = new SpringApplication(BackendApplication.class);
		application.addListeners(new ProfileGuard());
		return application;
	}

}
