package cl.goldenoddjobs.bff.controller;

import cl.goldenoddjobs.bff.messaging.ReportPublisher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final ReportPublisher publisher;

    public HealthController(ReportPublisher publisher) {
        this.publisher = publisher;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "ms-goldenoddjobs-bff",
                "broker", publisher.provider(),
                "time", Instant.now().toString());
    }
}
