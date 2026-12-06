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

import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTConditionalWriteRequestTest} template-method
 * bodies on a generated {@code {Entity}FT} for a {@code @Versioned}
 * entity exposing at least one unsafe write method.
 *
 * <p>
 * The suite drives RFC 7232 {@code If-Match} preconditions on
 * {@code PUT} (the anchor), and — gated by the corresponding toggle —
 * {@code DELETE} and {@code PATCH}. It needs a full {@code PUT} body
 * (id-bearing, SAME-mode) and a JSON Merge Patch body, both anchored
 * on the entity's first writable plain {@code String} field, so the
 * suite applies only to a SAME-mode entity that carries one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ConditionalWriteAccessMethods {

    /** JSON Merge Patch media type used in the PATCH strategy gate. */
    private static final String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /** Codegen literal for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    /** Sample patched value suffix appended to the anchor field name. */
    private static final String PATCHED_SUFFIX = " patched";

    private ConditionalWriteAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the write-side conditional suite applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.contract().isVersioned()
            && flags.writes().hasUpdateById()
            && metadata.naming().dtoTypology().isSame()
            && EmitterFields.firstMutableStringField(metadata) != null;
    }

    /**
     * Adds the write-side conditional template methods to the FT
     * builder when the suite applies; otherwise leaves it untouched.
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
        final String field = EmitterFields.firstMutableStringField(metadata);
        typeBuilder.addMethod(conditionalWriteBodyMethod(metadata));
        typeBuilder.addMethod(mergePatchBodyMethod(field));
    }

    /**
     * Returns whether the {@code DELETE} precondition suite applies: the write-side suite applies and the entity
     * exposes a delete endpoint.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when DELETE preconditions are asserted
     */
    static boolean deleteApplies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return applies(metadata, flags) && flags.writes().hasDeleteById();
    }

    /**
     * Returns whether the {@code PATCH} precondition suite applies: the write-side suite applies and the entity
     * exposes a patch endpoint.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when PATCH preconditions are asserted
     */
    static boolean patchApplies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return applies(metadata, flags) && flags.writes().hasPatchById();
    }

    /**
     * Returns whether the Merge Patch precondition suite applies: the {@code PATCH} suite applies and the entity
     * serves the Merge Patch strategy.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when Merge Patch preconditions are asserted
     */
    static boolean mergePatchApplies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return patchApplies(metadata, flags) && mergePatchEnabled(metadata);
    }

    private static MethodSpec conditionalWriteBodyMethod(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("getConditionalWriteBody")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addParameter(String.class, "idPath", Modifier.FINAL)
            .addStatement("return $S + idPath + $S", FtRequestBodyEmitter.idBodyPrefix(),
                FtRequestBodyEmitter.idBodySuffix(metadata))
            .build();
    }

    private static MethodSpec mergePatchBodyMethod(final String field) {

        final String body = "{\"" + field + "\":\"Sample " + field + PATCHED_SUFFIX + "\"}";

        return MethodSpec.methodBuilder("getConditionalMergePatchBody")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, body)
            .build();
    }

    private static boolean mergePatchEnabled(final EntityMetadata metadata) {

        final Set<PatchStrategy> allowed = metadata.patch().allowed();
        final List<String> consumes = metadata.apiMeta().contentTypes().consumes();
        return allowed.contains(PatchStrategy.MERGE_PATCH)
            && (consumes.isEmpty() || consumes.contains(MERGE_PATCH_MEDIA_TYPE));
    }
}
