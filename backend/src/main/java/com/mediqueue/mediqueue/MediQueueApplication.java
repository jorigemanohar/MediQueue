package com.mediqueue.mediqueue;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MediQueueApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediQueueApplication.class, args);
    }
}
