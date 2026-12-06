/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.spring.logging;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Servlet filter that binds the authenticated principal's name onto
 * the shared {@link LoggingContext} as
 * {@link CorrelationKeys#USER user.name} for the duration of a
 * request, so every log record emitted while a user is acting carries
 * their identity.
 *
 * <p>
 * Micrometer Tracing and Spring Boot already place {@code traceId} /
 * {@code spanId} into MDC for free when a tracer is on the classpath;
 * the authenticated principal is the one correlation field the
 * platform does not supply, so the framework adds it here. The value
 * is read through the vendor-neutral
 * {@link SecurityContextAccessor} — the filter never imports Spring
 * Security directly — and is omitted entirely on anonymous requests
 * (no {@code user.name} key is bound), so public endpoints produce
 * records without a misleading empty user field.
 * </p>
 *
 * <p>
 * The filter removes only its own key on the way out rather than
 * clearing the whole context, because the request-id binding is
 * owned by {@link MdcCorrelationIdFilter}, which performs the final
 * {@link LoggingContext#clear()}. Unbinding the single key keeps the
 * two filters order-independent and prevents a pooled servlet thread
 * from leaking the prior request's user into a subsequent anonymous
 * one.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LoggingContext
 * @see    CorrelationKeys
 * @see    SecurityContextAccessor
 * @see    MdcCorrelationIdFilter
 * @since  0.9.0
 */
public final class MdcUserContextFilter extends OncePerRequestFilter {

    /** The shared logging context binding correlation keys to MDC. */
    private final LoggingContext loggingContext;

    /** Vendor-neutral accessor for the currently-authenticated principal. */
    private final SecurityContextAccessor securityContextAccessor;

    /**
     * Creates the filter wired with the logging context the user name
     * is bound onto and the accessor it is read from.
     *
     * @param loggingContext          the shared logging context.
     * @param securityContextAccessor the accessor resolving the
     *                                current principal.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "Both collaborators are injected singleton shared beans, not encapsulated state.")
    public MdcUserContextFilter(
        final LoggingContext loggingContext, final SecurityContextAccessor securityContextAccessor) {

        super();
        this.loggingContext = loggingContext;
        this.securityContextAccessor = securityContextAccessor;
    }

    @Override
    @SuppressWarnings("checkstyle:RightCurly")
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        securityContextAccessor.currentPrincipal()
            .ifPresent(principal -> loggingContext.bind(CorrelationKeys.USER, principal.name()));

        try {

            filterChain.doFilter(request, response);
        } finally {

            loggingContext.unbind(CorrelationKeys.USER);
        }
    }
}
