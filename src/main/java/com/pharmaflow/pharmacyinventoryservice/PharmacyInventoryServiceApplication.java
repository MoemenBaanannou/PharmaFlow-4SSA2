package com.pharmaflow.pharmacyinventoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class PharmacyInventoryServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(PharmacyInventoryServiceApplication.class, args);
    }
}
