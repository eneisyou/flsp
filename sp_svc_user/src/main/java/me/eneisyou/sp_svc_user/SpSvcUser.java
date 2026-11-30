package me.eneisyou.sp_svc_user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "me.eneisyou")
public class SpSvcUser {

    public static void main(String[] args) {
        SpringApplication.run(SpSvcUser.class, args);
    }
}