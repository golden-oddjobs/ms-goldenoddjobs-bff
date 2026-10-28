package cl.goldenoddjobs.bff.service;

import cl.goldenoddjobs.bff.dto.ReportEvent;
import cl.goldenoddjobs.bff.messaging.MessagingException;
import cl.goldenoddjobs.bff.messaging.ReportPublisher;
import cl.goldenoddjobs.bff.model.Report;
import cl.goldenoddjobs.bff.model.ReportStatus;
import cl.goldenoddjobs.bff.repository.ReportRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ReportService {

    static final String DEFAULT_TYPE = "RESUMEN_GENERAL";

    private final ReportRepository repository;
    private final ReportPublisher publisher;
    private final ReportGenerator generator;

    public ReportService(ReportRepository repository, ReportPublisher publisher, ReportGenerator generator) {
        this.repository = repository;
        this.publisher = publisher;
        this.generator = generator;
    }

    public Report requestReport(String sub, String name, String email, String reportType) {
        Report report = new Report();
        report.setEventId(UUID.randomUUID());
        report.setRequesterSub(sub);
        report.setRequesterName(name);
        report.setEmail(email);
        report.setReportType(reportType == null || reportType.isBlank() ? DEFAULT_TYPE : reportType);
        report.setStatus(ReportStatus.PENDING);
        report.setCreatedAt(Instant.now());
        report = repository.save(report);

        ReportEvent event = new ReportEvent(
                report.getEventId(),
                ReportEvent.TYPE_REPORT_REQUESTED,
                report.getId(),
                sub,
                name,
                email,
                report.getReportType(),
                report.getCreatedAt());
        try {
            publisher.publish(event);
        } catch (MessagingException e) {
            report.setStatus(ReportStatus.ERROR);
            report.setSummary("Could not enqueue: " + e.getMessage());
            repository.save(report);
            throw e;
        }
        return report;
    }

    public List<Report> listAll() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    public void generate(UUID eventId) {
        repository.findByEventId(eventId).ifPresent(report -> {
            if (report.getStatus() == ReportStatus.GENERATED) {
                return;
            }
            report.setSummary(generator.generalSummary());
            report.setStatus(ReportStatus.GENERATED);
            report.setGeneratedAt(Instant.now());
            repository.save(report);
        });
    }
}
