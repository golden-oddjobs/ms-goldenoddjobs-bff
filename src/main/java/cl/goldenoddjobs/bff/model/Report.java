package cl.goldenoddjobs.bff.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "informe")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @JsonProperty("solicitanteSub")
    @Column(name = "solicitante_sub", nullable = false)
    private String requesterSub;

    @JsonProperty("solicitanteNombre")
    @Column(name = "solicitante_nombre")
    private String requesterName;

    @Column(name = "email")
    private String email;

    @JsonProperty("tipoInforme")
    @Column(name = "tipo_informe")
    private String reportType;

    @JsonProperty("estado")
    @Convert(converter = ReportStatusConverter.class)
    @Column(name = "estado")
    private ReportStatus status;

    @JsonProperty("resumen")
    @Column(name = "resumen", length = 2000)
    private String summary;

    @JsonProperty("creadoEn")
    @Column(name = "creado_en")
    private Instant createdAt;

    @JsonProperty("generadoEn")
    @Column(name = "generado_en")
    private Instant generatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public UUID getEventId() { return eventId; }
    public void setEventId(UUID eventId) { this.eventId = eventId; }
    public String getRequesterSub() { return requesterSub; }
    public void setRequesterSub(String requesterSub) { this.requesterSub = requesterSub; }
    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public ReportStatus getStatus() { return status; }
    public void setStatus(ReportStatus status) { this.status = status; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}
