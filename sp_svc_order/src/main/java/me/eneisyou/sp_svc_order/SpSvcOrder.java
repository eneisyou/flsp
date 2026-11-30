package me.eneisyou.sp_svc_order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "me.eneisyou")
public class SpSvcOrder {

    public static void main(String[] args) {
        SpringApplication.run(SpSvcOrder.class, args);
    }
}