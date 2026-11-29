package cl.goldenoddjobs.bff.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Sends operation events to the Kafka topic "operaciones" (fire-and-forget).
 * With events.enabled=false nothing is sent, so the service keeps working without Kafka.
 */
@Component
public class KafkaEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String topic;

    public KafkaEventPublisher(KafkaTemplate<String, String> kafkaTemplate,
                               ObjectMapper objectMapper,
                               @Value("${events.enabled:false}") boolean enabled,
                               @Value("${events.topic:operaciones}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.topic = topic;
    }

    @Override
    public void publish(OperationEvent event) {
        if (!enabled) {
            log.debug("Events disabled, not publishing {} {}", event.type(), event.eventId());
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(topic, event.entity().id(), json).whenComplete((result, error) -> {
                if (error != null) {
                    log.warn("Event {} {} was not published: {}", event.type(), event.eventId(), error.getMessage());
                } else {
                    log.info("Event {} {} published to {}", event.type(), event.eventId(), topic);
                }
            });
        } catch (Exception e) {
            log.warn("Event {} {} was not published: {}", event.type(), event.eventId(), e.getMessage());
        }
    }
}
