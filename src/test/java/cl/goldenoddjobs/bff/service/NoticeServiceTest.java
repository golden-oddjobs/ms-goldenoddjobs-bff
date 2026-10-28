package cl.goldenoddjobs.bff.service;

import cl.goldenoddjobs.bff.dto.NoticeRequest;
import cl.goldenoddjobs.bff.model.Notification;
import cl.goldenoddjobs.bff.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NoticeServiceTest {

    private NoticeRequest request(UUID id) {
        NoticeRequest request = new NoticeRequest();
        request.setEventId(id);
        request.setRecipientSub("sub-1");
        request.setTitle("Informe listo");
        return request;
    }

    @Test
    void createsTheNotificationTheFirstTime() {
        NotificationRepository repository = mock(NotificationRepository.class);
        UUID id = UUID.randomUUID();
        when(repository.existsByEventId(id)).thenReturn(false);

        assertTrue(new NoticeService(repository).register(request(id)));
        verify(repository).save(any(Notification.class));
    }

    @Test
    void ignoresADuplicateEvent() {
        NotificationRepository repository = mock(NotificationRepository.class);
        UUID id = UUID.randomUUID();
        when(repository.existsByEventId(id)).thenReturn(true);

        assertFalse(new NoticeService(repository).register(request(id)));
        verify(repository, never()).save(any());
    }

    @Test
    void ignoresTheConcurrentRaceOfTwoDeliveries() {
        NotificationRepository repository = mock(NotificationRepository.class);
        UUID id = UUID.randomUUID();
        when(repository.existsByEventId(id)).thenReturn(false);
        when(repository.save(any())).thenThrow(new DataIntegrityViolationException("unique"));

        assertFalse(new NoticeService(repository).register(request(id)));
    }
}
