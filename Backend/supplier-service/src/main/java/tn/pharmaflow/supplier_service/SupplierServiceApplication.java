package tn.pharmaflow.supplier_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.openfeign.EnableFeignClients;
import tn.pharmaflow.supplier_service.client.InventoryClient;
import tn.pharmaflow.supplier_service.config.InventoryProperties;
import tn.pharmaflow.supplier_service.messaging.config.MessagingProperties;

@SpringBootApplication
@EnableFeignClients(clients = InventoryClient.class)
@EnableConfigurationProperties({InventoryProperties.class, MessagingProperties.class})
public class SupplierServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(SupplierServiceApplication.class, args);
	}

}
