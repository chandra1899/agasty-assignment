package com.rag;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class DocumentQAApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocumentQAApplication.class, args);
    }
}
