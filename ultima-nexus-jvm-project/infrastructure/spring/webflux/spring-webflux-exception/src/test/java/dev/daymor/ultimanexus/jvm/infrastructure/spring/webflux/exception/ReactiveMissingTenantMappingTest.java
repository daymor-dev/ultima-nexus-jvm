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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that a missing tenant answers {@code 400 tenant_required} on the reactive stack even when the transaction
 * manager that opened a tenant-scoped JPA session reports it wrapped in its own exception.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMissingTenantMappingTest {

    /** The handler under test. */
    private final ReactiveControllerExceptionHandler handler = new ReactiveControllerExceptionHandler(
        new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS)));

    @Test
    void shouldAnswerBadRequestWhenTheMissingTenantArrivesWrapped() {

        final ResponseEntity<Object> response = handler.handleUnexpectedException(
            new IllegalStateException("Could not open JPA EntityManager", new TenantRequiredException()));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((ProblemDetail) response.getBody()).getTitle())
            .isEqualTo(TenantRequiredException.TENANT_REQUIRED_CODE);
    }
}
