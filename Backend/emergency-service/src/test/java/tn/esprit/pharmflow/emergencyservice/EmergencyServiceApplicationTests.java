package tn.esprit.pharmflow.emergencyservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "emergency.messaging.publish-enabled=false")
class EmergencyServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
