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

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Builds a method-level Swagger {@code @Parameter} annotation
 * documenting the
 * {@code draft-ietf-httpapi-idempotency-key-header-07}
 * {@code Idempotency-Key} request header. Attached to every
 * generated write-operation method whose entity carries
 * {@code @ApiMeta(idempotent = true)}.
 *
 * <p>
 * The framework only documents the header; server-side
 * request-id deduplication (storage, TTL, distributed locking) is
 * left to the application.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.annotation.ApiMeta#idempotent()
 * @since  0.9.0
 */
@Internal
public final class IdempotencyKeyParameterEmitter {

    /** HTTP header name documented by the emitted {@code @Parameter}. */
    private static final String HEADER_NAME = "Idempotency-Key";

    /** {@code @Parameter.name} attribute. */
    private static final String NAME = "name";

    /** {@code @Parameter.in} attribute. */
    private static final String IN = "in";

    /** {@code ParameterIn.HEADER} enum constant name. */
    private static final String HEADER_CONSTANT = "HEADER";

    /** {@code @Parameter.required} attribute. */
    private static final String REQUIRED = "required";

    /** {@code @Parameter.description} attribute. */
    private static final String DESCRIPTION = "description";

    /** Human-readable description of the header semantics. */
    private static final String DESCRIPTION_TEXT
        = "Per draft-ietf-httpapi-idempotency-key-header-07. Clients SHOULD send a UUID; "
            + "the server may replay the original response on subsequent retries with the same key. "
            + "Server-side deduplication is application-defined.";

    private IdempotencyKeyParameterEmitter() {

        // Not instantiable
    }

    /**
     * Returns the {@code @Parameter} annotation spec documenting
     * the {@code Idempotency-Key} request header on a generated
     * write-operation method.
     *
     * @return the annotation spec.
     */
    public static AnnotationSpec build() {

        return AnnotationSpec.builder(SpringOpenApiClassNames.PARAMETER)
            .addMember(NAME, "$S", HEADER_NAME)
            .addMember(IN, "$T.$L", SpringOpenApiClassNames.PARAMETER_IN, HEADER_CONSTANT)
            .addMember(REQUIRED, "$L", false)
            .addMember(DESCRIPTION, "$S", DESCRIPTION_TEXT)
            .build();
    }
}
