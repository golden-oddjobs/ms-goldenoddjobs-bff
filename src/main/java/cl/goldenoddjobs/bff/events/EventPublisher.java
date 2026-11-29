package cl.goldenoddjobs.bff.events;

public interface EventPublisher {

    /** Publishes an operation event. Never throws: a broker problem must not break the request. */
    void publish(OperationEvent event);
}
