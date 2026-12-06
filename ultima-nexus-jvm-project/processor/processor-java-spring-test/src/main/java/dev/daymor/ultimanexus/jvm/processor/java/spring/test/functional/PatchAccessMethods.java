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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTPatchByIdTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity exposing a {@code patchById}
 * surface and at least one writable plain {@code String} scalar.
 *
 * <p>
 * The three positive bodies are anchored on the same writable
 * {@code String} field: the merge-patch and typed bodies share the
 * {@code {"<field>":"<value>"}} object shape — for a SAME-mode request
 * topology the framework's typed {@code PatchRequest} IS the entity, so
 * the typed body equals the merge body — and the JSON-Patch body wraps
 * the same field in an RFC 6902 {@code replace} operation. The malformed
 * body drops the leading {@code "/"} from the JSON Pointer so the
 * controller rejects it with HTTP 400, and the alternate merge body
 * carries a different terminal value for the idempotency-collision test.
 * </p>
 *
 * <p>
 * The strategy-specific and idempotency-collision suites are separate mixins
 * chosen by {@link PatchSuiteGates}: the HTTP 422 collision test holds only
 * for an idempotent entity ({@code @ApiMeta(versioning = @Versioning(idempotent
 * = true))}) and a served Merge Patch strategy, so an entity without them is
 * not given the test at all. The body hooks below carry no {@code @Override},
 * so emitting one whose suite is not mixed in is harmless.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PatchAccessMethods {

    /** Suffix appended to a sampled string value to mark a patch mutation. */
    private static final String PATCHED_SUFFIX = " patched";

    /** Suffix appended to a sampled string value to mark the alternate body. */
    private static final String ALTERNATE_SUFFIX = " alternate";

    /** Sample-value prefix mirroring {@link FtSampleValue}'s string sample. */
    private static final String SAMPLE_PREFIX = "Sample ";

    /** The identifier field, never sent in a typed patch body. */
    private static final String ID_FIELD = "id";

    /** RFC 6902 JSON Patch wire-format media type. */
    private static final String JSON_PATCH_MEDIA_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch wire-format media type. */
    private static final String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /** JavaPoet template for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    private PatchAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the PATCH suite should be mixed in.
     *
     * <p>
     * The suite needs a {@code patchById} surface and a writable plain
     * {@code String} scalar to anchor the patch bodies on. The anchor is
     * a writable scalar present on both the request and response shapes,
     * so the suite applies to a SPLIT / SINGLE request topology too — the
     * patch body and the {@code application/json} typed-patch body target
     * only that writable scalar, which the split request shape accepts.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.writes().hasPatchById() && EmitterFields.firstMutableStringField(metadata) != null;
    }

    /**
     * Adds the PATCH template-method overrides to the builder when the
     * suite applies; otherwise leaves the builder untouched.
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
        final String field = requireField(metadata);
        final String patchedValue = SAMPLE_PREFIX + field + PATCHED_SUFFIX;
        final String alternateValue = SAMPLE_PREFIX + field + ALTERNATE_SUFFIX;

        final String mergeBody = mergeObject(field, patchedValue);

        typeBuilder.addMethod(bodyMethod("getValidJsonPatchBody", jsonPatchArray(field, patchedValue, true)));
        typeBuilder.addMethod(bodyMethod("getValidMergePatchBody", mergeBody));
        typeBuilder.addMethod(bodyMethod("getValidTypedPatchBody", typedBody(metadata, field, patchedValue)));
        typeBuilder
            .addMethod(bodyMethod("getMalformedJsonPointerPatchBody", jsonPatchArray(field, patchedValue, false)));
        typeBuilder.addMethod(bodyMethod("getAlternateValidMergePatchBody", mergeObject(field, alternateValue)));
    }

    /**
     * Returns whether RFC 7396 merge patch is served for the entity.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the strategy is allowed and its media type accepted
     */
    static boolean acceptsMergePatch(final EntityMetadata metadata) {

        return strategyAccepted(metadata.patch().allowed(), PatchStrategy.MERGE_PATCH,
            metadata.apiMeta().contentTypes().consumes(), MERGE_PATCH_MEDIA_TYPE);
    }

    /**
     * Returns whether RFC 6902 JSON patch is served for the entity.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the strategy is allowed and its media type accepted
     */
    static boolean acceptsJsonPatch(final EntityMetadata metadata) {

        return strategyAccepted(metadata.patch().allowed(), PatchStrategy.JSON_PATCH,
            metadata.apiMeta().contentTypes().consumes(), JSON_PATCH_MEDIA_TYPE);
    }

    private static boolean strategyAccepted(
        final Set<PatchStrategy> allowed, final PatchStrategy strategy, final List<String> consumes,
        final String mediaType) {

        return allowed.contains(strategy) && (consumes.isEmpty() || consumes.contains(mediaType));
    }

    private static String requireField(final EntityMetadata metadata) {

        final String field = EmitterFields.firstMutableStringField(metadata);

        if (field == null) {

            throw new IllegalStateException("patch suite requires a writable plain String field");
        }
        return field;
    }

    private static String mergeObject(final String field, final String value) {

        return "{\"" + field + "\":\"" + value + "\"}";
    }

    // An application/json PATCH deserializes into the whole request DTO, so an omitted field
    // arrives as null rather than "unchanged" — sending only the patched field would null out
    // every other one and fail on the first non-nullable column. The typed body is therefore a
    // COMPLETE valid object with just the anchor field carrying the patched value; merge-patch
    // and JSON-patch keep their sparse bodies, where absence really does mean unchanged.
    private static String typedBody(final EntityMetadata metadata, final String field, final String patchedValue) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final StringBuilder json = new StringBuilder("{");
        boolean first = true;

        for (final PropertyDescriptor property: metadata.properties()) {

            if (ID_FIELD.equals(property.fieldName()) || !EmitterFields.isWritableBodyScalar(metadata, property)) {

                continue;
            }
            final String value = typedFieldValue(property, field, patchedValue, ownership, metadata.propertyCatalog());

            if (value == null) {

                continue;
            }

            if (!first) {

                json.append(',');
            }
            json.append('"').append(property.fieldName()).append("\":").append(value);
            first = false;
        }
        return json.append('}').toString();
    }

    private static String jsonPatchArray(final String field, final String value, final boolean wellFormedPointer) {

        String pointer = field;

        if (wellFormedPointer) {

            pointer = "/" + field;
        }
        return "[{\"op\":\"replace\",\"path\":\"" + pointer + "\",\"value\":\"" + value + "\"}]";
    }

    // The owner keeps the subject the suite authenticates as, even in a complete typed body: a
    // PATCH that rewrote it to a sampled value would move the row out of the caller's own scope, and
    // the read that follows would then fail on a row the request itself gave away.
    private static @Nullable String typedFieldValue(
        final PropertyDescriptor property, final String anchorField, final String patchedValue,
        final OwnershipTestPlan ownership, final PropertyCatalog catalog) {

        if (anchorField.equals(property.fieldName())) {

            return '"' + patchedValue + '"';
        }

        if (ownership.ownsField(property.fieldName())) {

            return '"' + ownership.subject() + '"';
        }
        return FtSampleValue.jsonValue(property, catalog);
    }

    private static MethodSpec bodyMethod(final String name, final String body) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, body)
            .build();
    }
}
