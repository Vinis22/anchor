package dev.alencar.anchor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AnchorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnchorApplication.class, args);
    }
}