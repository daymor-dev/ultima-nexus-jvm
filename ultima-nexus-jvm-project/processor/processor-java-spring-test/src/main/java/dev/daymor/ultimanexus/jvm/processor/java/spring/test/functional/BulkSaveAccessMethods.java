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

import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTBulkSaveTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity exposing a body-driven
 * bulk-save surface ({@code @Bulk(operations = SAVE_ALL)}) and at least
 * one writable plain {@code String} field whose persisted column the
 * generator can over-fill.
 *
 * <p>
 * The valid body wraps two copies of the same writable-scalar object the
 * single-resource save body uses, inside the {@code {"items":[...]}}
 * envelope. The mixed body pairs one valid item with one item whose
 * chosen {@code String} field carries a value past the default
 * {@code varchar(255)} column width — accepted by request parsing (the
 * request shape has no size constraint) and rejected only at flush, so
 * it exercises the per-item deferred-failure path that yields a 207
 * Multi-Status under lenient handling (one success, one failure).
 * {@link BulkDeferredFailureAccessMethods} switches that test on where
 * nothing rejects the value before the database does.
 * </p>
 *
 * <p>
 * An entity whose first writable {@code String} field declares an
 * explicit larger column width would not fail at 256 characters; such an
 * entity is not sampled here and relies on a hand-written bulk-save FT.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkSaveAccessMethods {

    /** Number of items the synthesised valid and mixed bodies carry. */
    private static final int ITEM_COUNT = 2;

    /** Character count of the over-width value — past the default {@code varchar(255)}. */
    private static final int OVERSIZED_LENGTH = 300;

    /** JavaPoet template for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    private BulkSaveAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the bulk-save suite should be mixed in.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.bulk().hasBulkSave() && EmitterFields.firstMutableStringField(metadata) != null;
    }

    /**
     * Adds the bulk-save template-method overrides to the builder when
     * the suite applies; otherwise leaves the builder untouched.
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
        // Each item is a row of its own: two items carrying one value in a unique field cannot both be created.
        typeBuilder.addMethod(bodyMethod("getValidBulkSaveBody",
            envelope(SeedRows.body(metadata, 0, Map.of()), SeedRows.body(metadata, 1, Map.of()))));
        typeBuilder.addMethod(intMethod("getExpectedValidItemCount", ITEM_COUNT));
    }

    /**
     * Adds the mixed-body template method of {@code FTBulkSavePartialFailureTest} when the bulk-save suite
     * applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addMixedBody(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        final String validItem = SeedRows.body(metadata, 0, Map.of());
        final String oversizedItem
            = SeedRows.body(metadata, 1, Map.of(requireField(metadata), '"' + oversizedValue() + '"'));

        typeBuilder.addMethod(bodyMethod("getMixedBulkSaveBody", envelope(validItem, oversizedItem)));
    }

    private static String requireField(final EntityMetadata metadata) {

        final String field = EmitterFields.firstMutableStringField(metadata);

        if (field == null) {

            throw new IllegalStateException("bulk-save suite requires a writable plain String field");
        }
        return field;
    }

    private static String oversizedValue() {

        return "X".repeat(OVERSIZED_LENGTH);
    }

    private static String envelope(final String firstItem, final String secondItem) {

        return "{\"items\":[" + firstItem + ',' + secondItem + "]}";
    }

    private static MethodSpec bodyMethod(final String name, final String body) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, body)
            .build();
    }

    private static MethodSpec intMethod(final String name, final int value) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $L", value)
            .build();
    }
}
