package com.nexuspay.destips.endpoints;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Modes across the services: {@code X-Test-Mode: true} means mock, answered by the caller with stubs, so it must never
 * reach this operator (it would otherwise be taken for live). {@code X-Demo-Mode: true} is demo; no header is live.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class NoMockFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if ("true".equalsIgnoreCase(req.getHeader("X-Test-Mode"))) {
            res.setStatus(400);
            res.setContentType("application/json");
            res.getWriter().write("{\"statusCode\":\"RJCT\",\"reasonCode\":\"TE004\",\"name\":\"MOCK_NOT_ALLOWED\","
                    + "\"description\":\"X-Test-Mode (mock) requests are answered by the caller and must not reach destination-ips-operator; use X-Demo-Mode for demo\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
