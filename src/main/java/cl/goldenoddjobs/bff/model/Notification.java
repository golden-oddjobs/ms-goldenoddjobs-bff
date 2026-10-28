package cl.goldenoddjobs.bff.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notificacion")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true)
    private UUID eventId;

    @JsonProperty("destinatarioSub")
    @Column(name = "destinatario_sub", nullable = false)
    private String recipientSub;

    @JsonProperty("tipo")
    @Column(name = "tipo")
    private String type;

    @JsonProperty("titulo")
    @Column(name = "titulo")
    private String title;

    @JsonProperty("mensaje")
    @Column(name = "mensaje", length = 1000)
    private String message;

    @JsonProperty("leida")
    @Column(name = "leida")
    private boolean read;

    @JsonProperty("creadaEn")
    @Column(name = "creada_en")
    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public UUID getEventId() { return eventId; }
    public void setEventId(UUID eventId) { this.eventId = eventId; }
    public String getRecipientSub() { return recipientSub; }
    public void setRecipientSub(String recipientSub) { this.recipientSub = recipientSub; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
