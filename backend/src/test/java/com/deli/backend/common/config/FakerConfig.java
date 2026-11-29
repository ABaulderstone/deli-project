package com.deli.backend.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import com.github.javafaker.Faker;

@Configuration
@Profile("test")
public class FakerConfig {

    @Bean
    public Faker faker() {
        return new Faker();
    }
}
