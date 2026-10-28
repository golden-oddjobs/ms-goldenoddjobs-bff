package cl.goldenoddjobs.bff.messaging;

import cl.goldenoddjobs.bff.dto.ReportEvent;
import cl.goldenoddjobs.bff.service.NoticeService;
import cl.goldenoddjobs.bff.service.ReportService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;


@Component
@ConditionalOnProperty(name = "messaging.provider", havingValue = "rabbit")
public class RabbitReportListeners {

    private final ReportService reportService;
    private final NoticeService noticeService;

    public RabbitReportListeners(ReportService reportService, NoticeService noticeService) {
        this.reportService = reportService;
        this.noticeService = noticeService;
    }

    @RabbitListener(queues = "${messaging.rabbit.queue-report}")
    public void generateReport(ReportEvent event) {
        reportService.generate(event.eventId());
    }

    @RabbitListener(queues = "${messaging.rabbit.queue-db}")
    public void registerNotice(ReportEvent event) {
        noticeService.registerFromEvent(event);
    }
}
