package com.payments.nacha;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@EnableJpaRepositories
public class NachaProcessorApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(NachaProcessorApplication.class, args);
    }
}
