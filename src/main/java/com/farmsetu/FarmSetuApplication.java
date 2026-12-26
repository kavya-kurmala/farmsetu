package com.farmsetu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FarmSetuApplication {

    public static void main(String[] args) {
        // Always use Indian time, so order times, expiry dates and "today" are right on any host (e.g. a UTC cloud server).
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(FarmSetuApplication.class, args);
    }
}