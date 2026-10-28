package cl.goldenoddjobs.bff.service;

import cl.goldenoddjobs.bff.dto.NoticeRequest;
import cl.goldenoddjobs.bff.dto.ReportEvent;
import cl.goldenoddjobs.bff.model.Notification;
import cl.goldenoddjobs.bff.repository.NotificationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class NoticeService {

    private final NotificationRepository repository;

    public NoticeService(NotificationRepository repository) {
        this.repository = repository;
    }

    public boolean register(NoticeRequest request) {
        if (repository.existsByEventId(request.getEventId())) {
            return false;
        }
        Notification notification = new Notification();
        notification.setEventId(request.getEventId());
        notification.setRecipientSub(request.getRecipientSub());
        notification.setType(request.getType());
        notification.setTitle(request.getTitle());
        notification.setMessage(request.getMessage());
        notification.setRead(false);
        notification.setCreatedAt(Instant.now());
        try {
            repository.save(notification);
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }

    public boolean registerFromEvent(ReportEvent event) {
        NoticeRequest request = new NoticeRequest();
        request.setEventId(event.eventId());
        request.setRecipientSub(event.requesterSub());
        request.setType(event.type());
        request.setTitle("Informe procesado");
        request.setMessage("Tu informe " + event.reportType() + " (#" + event.reportId() + ") fue procesado.");
        return register(request);
    }

    public List<Notification> list(String sub) {
        return repository.findByRecipientSubOrderByCreatedAtDesc(sub);
    }
}
