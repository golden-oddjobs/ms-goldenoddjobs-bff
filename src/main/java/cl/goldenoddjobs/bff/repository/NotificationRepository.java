package cl.goldenoddjobs.bff.repository;

import cl.goldenoddjobs.bff.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientSubOrderByCreatedAtDesc(String recipientSub);
    boolean existsByEventId(UUID eventId);
}
