package com.changban;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class ChangbanApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChangbanApplication.class, args);
    }

}
