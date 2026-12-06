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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Spring MVC global exception handler that converts Spring
 * Security's {@link AccessDeniedException} and
 * {@link AuthenticationException} into RFC 9457 problem-detail
 * responses.
 *
 * <p>
 * Active when the
 * {@code configuration-spring-security} module is on the
 * classpath. Ordered at
 * {@link Ordered#HIGHEST_PRECEDENCE} so it runs before the
 * application's general-purpose advice — the {@code BaseException}
 * dispatch path is left untouched for non-security exceptions.
 * </p>
 * <ul>
 * <li>{@link AuthenticationException} (missing or invalid
 * credentials) maps to HTTP 401 with title
 * {@code "authentication_required"}.</li>
 * <li>{@link AccessDeniedException} (authenticated but lacks
 * authority) maps to HTTP 403 with title
 * {@code "access_denied"}.</li>
 * </ul>
 *
 * <p>
 * Detail strings deliberately do not echo the inner exception
 * message — Spring Security messages can leak the reason
 * authentication failed (e.g. {@code "Bad credentials"} vs
 * {@code "User account is locked"}), which is a known
 * username-enumeration vector. Clients receive a generic detail.
 * </p>
 *
 * {@snippet :
 * // Auto-registered by SecurityAutoConfig when Spring Security
 * // is on the classpath. To customise, declare a bean of this
 * // type and the auto-config backs off via
 * // @ConditionalOnMissingBean.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityExceptionHandler {

    /** RFC 9457 title for the 401 response. */
    static final String AUTH_REQUIRED_TITLE = "authentication_required";

    /** RFC 9457 title for the 403 response. */
    static final String ACCESS_DENIED_TITLE = "access_denied";

    /** Generic 401 detail. Deliberately does not echo Spring Security's inner message. */
    private static final String AUTH_REQUIRED_DETAIL = "Authentication is required to access this resource.";

    /** Generic 403 detail. */
    private static final String ACCESS_DENIED_DETAIL = "The authenticated principal lacks the required authority.";

    /**
     * Maps Spring Security's {@link AuthenticationException} to
     * HTTP 401 with an RFC 9457 problem-detail body.
     *
     * @param  ex the {@link AuthenticationException} thrown by the
     *            Spring Security filter chain.
     * @return    the 401 response carrying the problem-detail body.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthenticationException(final AuthenticationException ex) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, AUTH_REQUIRED_DETAIL);
        problem.setTitle(AUTH_REQUIRED_TITLE);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    /**
     * Maps Spring Security's {@link AccessDeniedException} to
     * HTTP 403 with an RFC 9457 problem-detail body.
     *
     * @param  ex the {@link AccessDeniedException} thrown by the
     *            Spring Security method-security or filter chain.
     * @return    the 403 response carrying the problem-detail body.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDeniedException(final AccessDeniedException ex) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ACCESS_DENIED_DETAIL);
        problem.setTitle(ACCESS_DENIED_TITLE);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }
}
