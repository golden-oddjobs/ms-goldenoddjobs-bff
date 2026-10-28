package cl.goldenoddjobs.bff.messaging;

import cl.goldenoddjobs.bff.dto.ReportEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;


@Component
@ConditionalOnProperty(name = "messaging.provider", havingValue = "sns", matchIfMissing = true)
public class SnsReportPublisher implements ReportPublisher {

    private static final Logger log = LoggerFactory.getLogger(SnsReportPublisher.class);

    private final SnsClient snsClient;
    private final ObjectMapper objectMapper;
    private final String topicArn;

    public SnsReportPublisher(SnsClient snsClient,
                              ObjectMapper objectMapper,
                              @Value("${messaging.sns.topic-arn:}") String topicArn) {
        this.snsClient = snsClient;
        this.objectMapper = objectMapper;
        this.topicArn = topicArn;
    }

    @Override
    public void publish(ReportEvent event) {
        if (topicArn == null || topicArn.isBlank()) {
            throw new MessagingException("SNS_TOPIC_ARN is not configured", null);
        }
        try {
            String json = objectMapper.writeValueAsString(event);
            PublishResponse response = snsClient.publish(PublishRequest.builder()
                    .topicArn(topicArn)
                    .subject(event.type())
                    .message(json)
                    .build());
            log.info("Event {} published to SNS (messageId={})", event.eventId(), response.messageId());
        } catch (JsonProcessingException e) {
            throw new MessagingException("Could not serialize the event", e);
        } catch (RuntimeException e) {
            throw new MessagingException("Could not publish to SNS: " + e.getMessage(), e);
        }
    }

    @Override
    public String provider() {
        return "sns";
    }
}
