package cl.goldenoddjobs.bff.controller;

import cl.goldenoddjobs.bff.dto.ReportRequest;
import cl.goldenoddjobs.bff.model.Report;
import cl.goldenoddjobs.bff.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/informes")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> requestReport(@RequestBody(required = false) @Valid ReportRequest body,
                                                             @AuthenticationPrincipal Jwt jwt) {
        String reportType = body == null ? null : body.getReportType();
        String email = emailFrom(body, jwt);
        String name = nameFrom(body, jwt, email);
        Report report = reportService.requestReport(jwt.getSubject(), name, email, reportType);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "mensaje", "Solicitud recibida con éxito",
                "informeId", report.getId(),
                "eventId", report.getEventId(),
                "estado", report.getStatus()));
    }

    @GetMapping("/informes")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Report> listReports() {
        return reportService.listAll();
    }

    private String emailFrom(ReportRequest body, Jwt jwt) {
        String fromToken = jwt.getClaimAsString("email");
        if (looksLikeEmail(fromToken)) {
            return fromToken;
        }
        String fromBody = body == null ? null : body.getEmail();
        if (looksLikeEmail(fromBody)) {
            return fromBody;
        }
        String username = jwt.getClaimAsString("username");
        return looksLikeEmail(username) ? username : null;
    }

    private String nameFrom(ReportRequest body, Jwt jwt, String email) {
        if (body != null && body.getName() != null && !body.getName().isBlank()) {
            return body.getName().trim();
        }
        String fromToken = jwt.getClaimAsString("name");
        if (fromToken != null && !fromToken.isBlank()) {
            return fromToken;
        }
        return email != null ? email : jwt.getClaimAsString("username");
    }

    private boolean looksLikeEmail(String value) {
        return value != null && value.contains("@");
    }
}
