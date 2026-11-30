package tn.pharmaflow.order_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@EnableFeignClients(basePackages = {"tn.pharmaflow.order_service", "tn.esprit.pharmaflow.order"})
@ComponentScan(basePackages = {"tn.pharmaflow.order_service", "tn.esprit.pharmaflow.order"})
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
