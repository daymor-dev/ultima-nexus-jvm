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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTBulkPatchTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity exposing a body-driven
 * bulk-patch surface ({@code @Bulk(operations = PATCH_ALL)}) with a
 * writable plain {@code String} field to patch.
 *
 * <p>
 * Each bulk-patch item is an {@code {"id":"<id>","patch":<document>}}
 * pair inside an {@code {"items":[…]}} envelope; the JSON-Patch variant
 * carries an RFC 6902 array and the Merge-Patch variant an RFC 7396
 * object, both targeting the chosen {@code String} field. The valid
 * bodies persist two rows through the repository and bind each id to a
 * patch; the mixed body's partial-failure test runs only where
 * {@link BulkDeferredFailureAccessMethods} proves its over-width value
 * fails at the database.
 * </p>
 *
 * <p>
 * An entity with no writable {@code String} field is not sampled and
 * relies on a hand-written bulk-patch FT.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkPatchAccessMethods {

    /** Number of items the synthesised valid and mixed bodies carry. */
    private static final int ITEM_COUNT = 2;

    /** Character count of the over-width value — past the default {@code varchar(255)}. */
    private static final int OVERSIZED_LENGTH = 300;

    /** Value the valid patch writes onto the chosen field. */
    private static final String PATCHED_VALUE = "Patched";

    /** Opening of the {@code {"items":[}} bulk envelope, up to the first item's id-value opening quote. */
    private static final String ENVELOPE_OPEN = "{\"items\":[{\"id\":\"";

    /** Separator between two {@code {"id":"…","patch":…}} items, up to the next id-value opening quote. */
    private static final String ITEM_SEPARATOR = "},{\"id\":\"";

    /** Closing of the bulk envelope after the last item. */
    private static final String ENVELOPE_CLOSE = "}]}";

    /** Codegen format concatenating the two-item envelope around the runtime ids. */
    private static final String TWO_ITEM_RETURN = "return $S + firstId + $S + secondId + $S";

    private BulkPatchAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the bulk-patch suite should be mixed in.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.bulk().hasBulkPatch() && EmitterFields.firstMutableStringField(metadata) != null;
    }

    /**
     * Adds the bulk-patch template-method overrides to the builder when
     * the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param target      where the patched rows are seeded
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SeedTarget target) {

        if (!applies(metadata, flags)) {

            return;
        }
        final String field = EmitterFields.firstMutableStringField(metadata);
        final boolean hasSave = flags.writes().hasSave();

        final String first = patchedValue(metadata, field, 0);
        final String second = patchedValue(metadata, field, 1);

        typeBuilder.addMethod(patchBodyMethod("createValidBulkJsonPatchBody", metadata, hasSave, target,
            jsonPatchItem(field, first), jsonPatchItem(field, second)));
        typeBuilder.addMethod(patchBodyMethod("createValidBulkMergePatchBody", metadata, hasSave, target,
            mergePatchItem(field, first), mergePatchItem(field, second)));
        emitCounts(typeBuilder, metadata, flags);
    }

    /**
     * Adds the mixed-body template method of {@code FTBulkPatchPartialFailureTest} when the bulk-patch suite
     * applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param target      where the patched rows are seeded
     */
    static void addMixedBody(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SeedTarget target) {

        if (!applies(metadata, flags)) {

            return;
        }
        final String field = EmitterFields.firstMutableStringField(metadata);

        typeBuilder.addMethod(patchBodyMethod("createMixedBulkPatchBody", metadata, flags.writes().hasSave(), target,
            mergePatchItem(field, patchedValue(metadata, field, 0)),
            mergePatchItem(field, "X".repeat(OVERSIZED_LENGTH))));
    }

    // The two patched rows are the first two seeded rows; a unique field patched on both takes a value of its own
    // per item, past every seeded row, or the second item would collide with the first.
    private static String patchedValue(final EntityMetadata metadata, final String field, final int item) {

        return SeedRows.text(metadata, field, BulkUpdateAccessMethods.SEEDED_ROWS + item, PATCHED_VALUE);
    }

    private static void emitCounts(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        // FTBulkSaveTest / FTBulkUpdateTest / FTBulkPatchTest all declare getExpectedValidItemCount() with the same
        // two-item contract, so when an earlier suite is also mixed in it already supplies the single implementation
        // that satisfies all three — emitting it again would be a duplicate.
        if (BulkSaveAccessMethods.applies(metadata, flags) || BulkUpdateAccessMethods.applies(metadata, flags)) {

            return;
        }
        typeBuilder.addMethod(intMethod("getExpectedValidItemCount", ITEM_COUNT));
    }

    private static MethodSpec patchBodyMethod(
        final String name, final EntityMetadata metadata, final boolean hasSave, final SeedTarget target,
        final String firstPatch, final String secondPatch) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(name).addModifiers(Modifier.PUBLIC).returns(String.class);
        BulkUpdateAccessMethods.persistTwoRows(method, metadata, hasSave, target);

        return method
            .addStatement(TWO_ITEM_RETURN, ENVELOPE_OPEN, firstPatch + ITEM_SEPARATOR, secondPatch + ENVELOPE_CLOSE)
            .build();
    }

    private static String mergePatchItem(final String field, final String value) {

        return "\",\"patch\":{\"" + field + "\":\"" + value + "\"}";
    }

    private static String jsonPatchItem(final String field, final String value) {

        return "\",\"patch\":[{\"op\":\"replace\",\"path\":\"/" + field + "\",\"value\":\"" + value + "\"}]";
    }

    private static MethodSpec intMethod(final String name, final int value) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $L", value)
            .build();
    }
}
