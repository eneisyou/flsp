package me.eneisyou.svc_order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "me.eneisyou")
public class SvcOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(SvcOrderApplication.class, args);
    }
}