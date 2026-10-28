package cl.goldenoddjobs.bff.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class ApiSecretFilter extends OncePerRequestFilter {

    public static final String HEADER = "x-api-secret";

    private final byte[] secret;
    private final boolean enforceOnAll;

    public ApiSecretFilter(String secret, boolean enforceOnAll) {
        this.secret = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        this.enforceOnAll = enforceOnAll;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean secretRequired = path.equals("/api/notice")
                || (enforceOnAll && path.startsWith("/api/") && !path.equals("/api/health"));

        if (secretRequired && !"OPTIONS".equalsIgnoreCase(request.getMethod()) && !hasValidSecret(request)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"invalid or missing x-api-secret\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean hasValidSecret(HttpServletRequest request) {
        String received = request.getHeader(HEADER);
        if (received == null || secret.length == 0) {
            return false;
        }
        return MessageDigest.isEqual(secret, received.getBytes(StandardCharsets.UTF_8));
    }
}
