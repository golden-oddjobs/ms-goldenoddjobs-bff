package cl.goldenoddjobs.bff.messaging;

import cl.goldenoddjobs.bff.dto.ReportEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "messaging.provider", havingValue = "rabbit")
public class RabbitReportPublisher implements ReportPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitReportPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;

    public RabbitReportPublisher(RabbitTemplate rabbitTemplate,
                                 @Value("${messaging.rabbit.exchange}") String exchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
    }

    @Override
    public void publish(ReportEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchange, "", event);
            log.info("Event {} published to RabbitMQ (exchange={})", event.eventId(), exchange);
        } catch (RuntimeException e) {
            throw new MessagingException("Could not publish to RabbitMQ: " + e.getMessage(), e);
        }
    }

    @Override
    public String provider() {
        return "rabbit";
    }
}
