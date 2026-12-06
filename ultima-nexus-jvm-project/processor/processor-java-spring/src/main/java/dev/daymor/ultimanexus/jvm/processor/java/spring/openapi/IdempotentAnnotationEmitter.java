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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Builds the runtime
 * {@code @dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.Idempotent}
 * marker the framework's {@code IdempotencyKeyFilter} reads at
 * request time to opt a generated write method into
 * {@code Idempotency-Key} dedup processing per
 * {@code draft-ietf-httpapi-idempotency-key-header-07}.
 *
 * <p>
 * The marker is stamped per-method, alongside the existing
 * {@link IdempotencyKeyParameterEmitter} spec-side
 * {@code @Parameter} that documents the header to
 * {@code springdoc-openapi} clients.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    IdempotencyKeyParameterEmitter
 * @since  0.9.0
 */
@Internal
public final class IdempotentAnnotationEmitter {

    /** Simple name of both runtime markers. */
    private static final String MARKER = "Idempotent";

    /** FQN of the runtime marker in the idempotency infrastructure module. */
    private static final ClassName IDEMPOTENT
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency", MARKER);

    /** FQN of the reactive runtime marker in the WebFlux REST module. */
    private static final ClassName REACTIVE_IDEMPOTENT
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest", MARKER);

    private IdempotentAnnotationEmitter() {

        // Not instantiable
    }

    /**
     * Returns the {@code @Idempotent} marker annotation spec.
     *
     * @return the annotation spec.
     */
    public static AnnotationSpec build() {

        return AnnotationSpec.builder(IDEMPOTENT).build();
    }

    /**
     * Returns the reactive {@code @Idempotent} marker annotation spec, read by the WebFlux idempotency filter.
     *
     * @return the annotation spec.
     */
    public static AnnotationSpec reactive() {

        return AnnotationSpec.builder(REACTIVE_IDEMPOTENT).build();
    }
}
