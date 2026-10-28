package cl.goldenoddjobs.bff.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.UUID;

public record ReportEvent(
        UUID eventId,
        @JsonProperty("tipo") String type,
        @JsonProperty("informeId") Long reportId,
        @JsonProperty("solicitanteSub") String requesterSub,
        @JsonProperty("solicitanteNombre") String requesterName,
        String email,
        @JsonProperty("tipoInforme") String reportType,
        @JsonProperty("solicitadoEn") Instant requestedAt
) {
    public static final String TYPE_REPORT_REQUESTED = "INFORME_SOLICITADO";
}
