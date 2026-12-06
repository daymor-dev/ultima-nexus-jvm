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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Answers a request the servlet chain refused with the framework's problem
 * body: {@code 401} without a credential, {@code 403} to a caller lacking the
 * role.
 *
 * @author Malcolm Rozé
 * @see    ChainProblems
 * @since  0.9.0
 */
final class ProblemResponses implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(
        final HttpServletRequest request, final HttpServletResponse response,
        final AuthenticationException authException)
        throws IOException {

        write(response, HttpServletResponse.SC_UNAUTHORIZED, ChainProblems.authenticationRequired());
    }

    @Override
    public void handle(
        final HttpServletRequest request, final HttpServletResponse response,
        final AccessDeniedException accessDeniedException)
        throws IOException {

        write(response, HttpServletResponse.SC_FORBIDDEN, ChainProblems.accessDenied());
    }

    private static void write(final HttpServletResponse response, final int status, final byte[] body)
        throws IOException {

        response.setStatus(status);
        response.setContentType(ChainProblems.MEDIA_TYPE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }
}
