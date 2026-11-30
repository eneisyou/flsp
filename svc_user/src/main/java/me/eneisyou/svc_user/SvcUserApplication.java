package me.eneisyou.svc_user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "me.eneisyou")
public class SvcUserApplication {

    public static void main(String[] args) {
        SpringApplication.run(SvcUserApplication.class, args);
    }
}