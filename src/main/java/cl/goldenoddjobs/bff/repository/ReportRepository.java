package cl.goldenoddjobs.bff.repository;

import cl.goldenoddjobs.bff.model.Report;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportRepository extends JpaRepository<Report, Long> {
    List<Report> findAllByOrderByCreatedAtDesc();
    Optional<Report> findByEventId(UUID eventId);
}
