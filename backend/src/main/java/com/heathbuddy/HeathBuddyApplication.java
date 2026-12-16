package com.heathbuddy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class HeathBuddyApplication {
    public static void main(String[] args) {
        SpringApplication.run(HeathBuddyApplication.class, args);
    }
}
