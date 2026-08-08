package mu.trolley.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Minimal shared-secret guard for /api/admin/** endpoints (CSV import, manual
 * sync trigger). Set ADMIN_API_KEY in your environment before deploying —
 * with no key configured, admin endpoints are refused entirely rather than
 * left open.
 *
 * This is intentionally simple. For anything beyond a small internal ops
 * tool, replace this with proper authentication (Spring Security +
 * OAuth2/JWT, SSO, etc.) and role-based access instead of a single shared key.
 */
@Component
public class AdminApiKeyFilter extends OncePerRequestFilter {

    @Value("${trolley.admin.api-key:}")
    private String configuredKey;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        if (!request.getRequestURI().startsWith("/api/admin/")) {
            chain.doFilter(request, response);
            return;
        }

        String providedKey = request.getHeader("X-Admin-Key");

        if (configuredKey == null || configuredKey.isBlank()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Admin API is disabled: set the ADMIN_API_KEY environment variable to enable it.");
            return;
        }

        if (providedKey == null || !providedKey.equals(configuredKey)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing or invalid X-Admin-Key header.");
            return;
        }

        chain.doFilter(request, response);
    }
}
