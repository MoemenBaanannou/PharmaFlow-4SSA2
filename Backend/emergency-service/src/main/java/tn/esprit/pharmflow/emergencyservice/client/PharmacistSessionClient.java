package tn.esprit.pharmflow.emergencyservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "user-service")
public interface PharmacistSessionClient {

    @GetMapping("/api/users/pharmacists/session")
    Pharmacist pharmacist(@RequestHeader(HttpHeaders.COOKIE) String cookie);

    record Pharmacist(Long id) {}
}
