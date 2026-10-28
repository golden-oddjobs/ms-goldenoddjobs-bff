package cl.goldenoddjobs.bff.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


@Configuration
@ConditionalOnProperty(name = "messaging.provider", havingValue = "rabbit")
public class RabbitConfig {

    @Bean
    public FanoutExchange reportExchange(@Value("${messaging.rabbit.exchange}") String name) {
        return new FanoutExchange(name, true, false);
    }

    @Bean
    public Queue reportQueue(@Value("${messaging.rabbit.queue-report}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Queue dbReportQueue(@Value("${messaging.rabbit.queue-db}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Binding reportBinding(Queue reportQueue, FanoutExchange reportExchange) {
        return BindingBuilder.bind(reportQueue).to(reportExchange);
    }

    @Bean
    public Binding dbReportBinding(Queue dbReportQueue, FanoutExchange reportExchange) {
        return BindingBuilder.bind(dbReportQueue).to(reportExchange);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
