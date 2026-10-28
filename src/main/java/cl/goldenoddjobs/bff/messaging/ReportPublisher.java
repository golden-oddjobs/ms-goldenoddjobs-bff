package cl.goldenoddjobs.bff.messaging;

import cl.goldenoddjobs.bff.dto.ReportEvent;

public interface ReportPublisher {

    void publish(ReportEvent event);

    String provider();
}
