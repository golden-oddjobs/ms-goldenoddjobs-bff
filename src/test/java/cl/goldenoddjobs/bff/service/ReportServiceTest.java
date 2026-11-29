package cl.goldenoddjobs.bff.service;

import cl.goldenoddjobs.bff.dto.ReportEvent;
import cl.goldenoddjobs.bff.events.EventPublisher;
import cl.goldenoddjobs.bff.events.OperationEvent;
import cl.goldenoddjobs.bff.messaging.MessagingException;
import cl.goldenoddjobs.bff.messaging.ReportPublisher;
import cl.goldenoddjobs.bff.model.Report;
import cl.goldenoddjobs.bff.model.ReportStatus;
import cl.goldenoddjobs.bff.repository.ReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportServiceTest {

    private ReportRepository repository;
    private ReportPublisher publisher;
    private ReportGenerator generator;
    private EventPublisher events;
    private ReportService service;

    @BeforeEach
    void setUp() {
        repository = mock(ReportRepository.class);
        publisher = mock(ReportPublisher.class);
        generator = mock(ReportGenerator.class);
        events = mock(EventPublisher.class);
        service = new ReportService(repository, publisher, generator, events);
        when(repository.save(any(Report.class))).thenAnswer(invocation -> {
            Report report = invocation.getArgument(0);
            if (report.getId() == null) report.setId(7L);
            return report;
        });
    }

    @Test
    void requestReportSavesPendingAndPublishesSameEventId() {
        Report report = service.requestReport("sub-1", "Ana Admin", "a@b.cl", null);

        assertEquals(ReportStatus.PENDING, report.getStatus());
        assertEquals("RESUMEN_GENERAL", report.getReportType());

        ArgumentCaptor<ReportEvent> captor = ArgumentCaptor.forClass(ReportEvent.class);
        verify(publisher).publish(captor.capture());
        assertEquals(report.getEventId(), captor.getValue().eventId());
        assertEquals("sub-1", captor.getValue().requesterSub());
        assertEquals("Ana Admin", captor.getValue().requesterName());
        assertEquals("a@b.cl", captor.getValue().email());
        assertEquals(ReportEvent.TYPE_REPORT_REQUESTED, captor.getValue().type());
    }

    @Test
    void requestingAReportIsWrittenToTheAuditLog() {
        service.requestReport("sub-1", "Ana Admin", "a@b.cl", null);

        ArgumentCaptor<OperationEvent> captor = ArgumentCaptor.forClass(OperationEvent.class);
        verify(events).publish(captor.capture());
        assertEquals("REPORT_REQUESTED", captor.getValue().type());
        assertEquals("a@b.cl", captor.getValue().actor().email());
        assertEquals("ADMIN", captor.getValue().actor().role());
        assertEquals("7", captor.getValue().entity().id());
    }

    @Test
    void ifTheBrokerFailsTheReportIsMarkedAsErrorAndTheExceptionPropagates() {
        doThrow(new MessagingException("down", null)).when(publisher).publish(any());

        assertThrows(MessagingException.class, () -> service.requestReport("sub-1", null, null, "X"));

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(repository, times(2)).save(captor.capture());
        assertEquals(ReportStatus.ERROR, captor.getValue().getStatus());
    }

    @Test
    void generateIsIdempotent() {
        UUID id = UUID.randomUUID();
        Report alreadyGenerated = new Report();
        alreadyGenerated.setStatus(ReportStatus.GENERATED);
        when(repository.findByEventId(id)).thenReturn(Optional.of(alreadyGenerated));

        service.generate(id);

        verify(repository, never()).save(any());
        verifyNoInteractions(generator);
    }

    @Test
    void generateMarksAPendingReportAsGenerated() {
        UUID id = UUID.randomUUID();
        Report pending = new Report();
        pending.setStatus(ReportStatus.PENDING);
        when(repository.findByEventId(id)).thenReturn(Optional.of(pending));
        when(generator.generalSummary()).thenReturn("summary");

        service.generate(id);

        assertEquals(ReportStatus.GENERATED, pending.getStatus());
        assertEquals("summary", pending.getSummary());
        assertNotNull(pending.getGeneratedAt());
    }

    @Test
    void listAllReturnsEveryReportNewestFirst() {
        Report newest = new Report();
        when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(java.util.List.of(newest));

        assertEquals(java.util.List.of(newest), service.listAll());
    }
}
