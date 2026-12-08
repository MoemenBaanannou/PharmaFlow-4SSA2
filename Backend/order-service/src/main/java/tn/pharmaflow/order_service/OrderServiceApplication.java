package tn.pharmaflow.order_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;

@OpenAPIDefinition(info = @Info(title = "PharmFlow Order API", version = "v1"),
        servers = @Server(url = "/"))
@SpringBootApplication
@EntityScan("tn.esprit.pharmaflow.order")
@EnableJpaRepositories("tn.esprit.pharmaflow.order.repository")
@EnableFeignClients(basePackages = {"tn.pharmaflow.order_service", "tn.esprit.pharmaflow.order"})
@ComponentScan(basePackages = {"tn.pharmaflow.order_service", "tn.esprit.pharmaflow.order"})
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
