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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTIdempotencyKeyTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity opting into the
 * {@code Idempotency-Key} replay workflow via
 * {@code @ApiMeta(versioning = @Versioning(idempotent = true))}.
 *
 * <p>
 * The suite POSTs the same body twice with the same key (asserting a
 * byte-equal replay carrying {@code Cache-Control: no-store}) and the
 * same key with a different body (asserting {@code 422}). Both need a
 * fresh-but-valid body on every call, so the chosen {@code String}
 * field's value is supplied at runtime from {@link UUID#randomUUID()}
 * — guaranteeing that two {@code createWriteRequestJson()} calls yield
 * distinct payloads.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class IdempotencyAccessMethods {

    /** The suite's count of the write requests it has built. */
    private static final String WRITE_REQUESTS = "writeRequests";

    /** The row index of the request being built. */
    private static final String ROW = "row";

    private IdempotencyAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the idempotency suite should be mixed in.
     *
     * <p>
     * Requires the entity to opt into idempotency, expose a
     * {@code save} (POST) surface, and carry a writable plain
     * {@code String} field to anchor the per-call-unique body on
     * (without one the collision test could not produce two distinct
     * payloads).
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.behaviour().isIdempotent()
            && flags.writes().hasSave()
            && EmitterFields.firstMutableStringField(metadata) != null;
    }

    /**
     * Adds the idempotency template-method overrides to the builder
     * when the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        final String uniqueField = EmitterFields.firstMutableStringField(metadata);
        typeBuilder.addField(FieldSpec.builder(int.class, WRITE_REQUESTS, Modifier.PRIVATE).build());
        typeBuilder.addMethod(writeRequestJsonOverride(metadata, uniqueField));
        typeBuilder.addMethod(idempotencyKeyOverride());
    }

    // Every call is a row of its own: the random value sets the payloads apart, and the call count gives each
    // unique field a value no earlier call of the test used.
    private static MethodSpec writeRequestJsonOverride(final EntityMetadata metadata, @Nullable final String field) {

        final Map<String, CodeBlock> computed = new LinkedHashMap<>();

        if (field != null) {

            computed.put(field, CodeBlock.of("$S + $T.randomUUID() + $S", "\"", UUID.class, "\""));
        }
        return MethodSpec.methodBuilder("createWriteRequestJson")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("final int $N = $N++", ROW, WRITE_REQUESTS)
            .addStatement("return $L",
                OwnedParentAccessMethods.named(metadata,
                    SeedRows.body(metadata, ROW, Collections.unmodifiableMap(computed))))
            .build();
    }

    private static MethodSpec idempotencyKeyOverride() {

        return MethodSpec.methodBuilder("getIdempotencyKeyForRequest")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S + $T.randomUUID()", "idem-key-", UUID.class)
            .build();
    }
}
