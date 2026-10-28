package cl.goldenoddjobs.bff.controller;

import cl.goldenoddjobs.bff.dto.ReportRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ReportControllerSecurityTest {

    private static final String ADMIN_ONLY = "hasRole('ADMIN')";

    @Test
    void requestingAReportRequiresTheAdminRoleOnTheServer() throws Exception {
        Method method = ReportController.class.getMethod("requestReport", ReportRequest.class, Jwt.class);
        PreAuthorize rule = method.getAnnotation(PreAuthorize.class);
        assertNotNull(rule, "requestReport must be protected with @PreAuthorize");
        assertEquals(ADMIN_ONLY, rule.value());
    }

    @Test
    void listingReportsRequiresTheAdminRoleOnTheServer() throws Exception {
        Method method = ReportController.class.getMethod("listReports");
        PreAuthorize rule = method.getAnnotation(PreAuthorize.class);
        assertNotNull(rule, "listReports must be protected with @PreAuthorize");
        assertEquals(ADMIN_ONLY, rule.value());
    }
}
