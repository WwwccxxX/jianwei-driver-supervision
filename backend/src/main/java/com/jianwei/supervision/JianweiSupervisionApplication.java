package com.jianwei.supervision;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class JianweiSupervisionApplication {
    public static void main(String[] args) {
        SpringApplication.run(JianweiSupervisionApplication.class, args);
    }
}
