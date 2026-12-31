package com.zunzuntodo.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rejects every request that does not carry the shared secret added by the
 * Next.js proxy.
 *
 * <p>Cloud Run is publicly reachable, so this filter is what makes the API
 * reachable only through Vercel — and what makes the client IP in
 * {@code X-Forwarded-For} trustworthy for rate limiting (SDS 5.5, decision 11).
 * The health endpoint is exempt so Cloud Run start-up checks and the web app's
 * status check can reach it.
 */
public class OriginSecretFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Origin-Secret";

    static final String HEALTH_PATH = "/api/actuator/health";

    private final byte[] expectedSecret;

    public OriginSecretFilter(String originSecret) {
        this.expectedSecret = originSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return HEALTH_PATH.equals(path) || path.startsWith(HEALTH_PATH + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (matchesSecret(request.getHeader(HEADER))) {
            chain.doFilter(request, response);
            return;
        }
        reject(response);
    }

    private boolean matchesSecret(String presented) {
        if (presented == null) {
            return false;
        }
        // Constant-time comparison: the length difference is not a secret, but
        // the contents are.
        return MessageDigest.isEqual(presented.getBytes(StandardCharsets.UTF_8), this.expectedSecret);
    }

    private void reject(HttpServletResponse response) throws IOException {
        response.resetBuffer();
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("""
                {"type":"about:blank",\
                "title":"Forbidden",\
                "status":403,\
                "detail":"This API is reached through the application only."}""");
        response.getWriter().flush();
    }

}
