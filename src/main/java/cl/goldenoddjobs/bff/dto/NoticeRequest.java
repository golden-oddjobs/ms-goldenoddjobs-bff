package cl.goldenoddjobs.bff.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class NoticeRequest {

    @NotNull
    private UUID eventId;

    @JsonProperty("destinatarioSub")
    @NotBlank
    private String recipientSub;

    @JsonProperty("tipo")
    @Size(max = 60)
    private String type;

    @JsonProperty("titulo")
    @NotBlank
    @Size(max = 200)
    private String title;

    @JsonProperty("mensaje")
    @Size(max = 1000)
    private String message;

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
}
