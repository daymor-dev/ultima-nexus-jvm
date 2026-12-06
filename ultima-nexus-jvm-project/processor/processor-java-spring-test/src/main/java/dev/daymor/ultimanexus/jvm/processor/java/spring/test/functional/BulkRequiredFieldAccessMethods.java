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

import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTBulkSaveRequiredFieldTest} template-method overrides on a
 * generated FT class whose entity serves a bulk create and has a field a
 * create must carry.
 *
 * <p>
 * The suite posts a bulk-create envelope whose first item is the valid create
 * body and whose second leaves the required field out, and expects
 * {@code 400} naming {@code items[1].<field>} with the stored-row count
 * unchanged. The count is read from the collection's total, so the suite
 * applies only when the entity serves an offset-paged find-all; its JSON path
 * follows the wire shape — {@code $.page.totalElements} for a HAL
 * {@code PagedModel}, {@code $.totalElementsOrNull} for a raw page.
 * </p>
 *
 * {@snippet :
 * BulkRequiredFieldAccessMethods.mixinOf(metadata, flags).ifPresent(interfaces::add);
 * BulkRequiredFieldAccessMethods.addAll(typeBuilder, metadata, flags);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkRequiredFieldAccessMethods {

    /** The hook naming the required field, shared with the single-create suite. */
    private static final String REQUIRED_FIELD_HOOK = "getRequiredFieldName";

    private BulkRequiredFieldAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns the bulk required-field suite when it applies.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the mixin, or empty when it does not apply
     */
    static Optional<ClassName> mixinOf(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return requiredField(metadata, flags).map(field -> WriteContractTestClassNames.FT_BULK_REQUIRED_FIELD_TEST);
    }

    /**
     * Adds the suite's override hooks when it applies; otherwise leaves the
     * builder untouched. The required-field and stored-count hooks are added
     * only when another suite has not already declared them.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        requiredField(metadata, flags).ifPresent(field -> {

            if (!FtOverrideMethods.declares(typeBuilder, REQUIRED_FIELD_HOOK)) {

                typeBuilder.addMethod(FtOverrideMethods.stringReturn(REQUIRED_FIELD_HOOK, field));
            }
            typeBuilder.addMethod(
                FtOverrideMethods.stringReturn("getBulkSaveBodyMissingRequiredField", envelope(metadata, field)));

            if (!FtOverrideMethods.declares(typeBuilder, FtOverrideMethods.STORED_COUNT_PATH_HOOK)) {

                typeBuilder.addMethod(FtOverrideMethods.storedCountPath(flags));
            }
        });
    }

    private static Optional<String> requiredField(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!flags.bulk().hasBulkSave() || !flags.reads().hasFindAll() || flags.reads().hasCursorPagination()) {

            return Optional.empty();
        }
        return RequiredOnCreateAccessMethods.requiredCreateField(metadata);
    }

    private static String envelope(final EntityMetadata metadata, final String field) {

        return "{\"items\":["
            + FtRequestBodyEmitter.bodyObject(metadata, false)
            + ','
            + FtRequestBodyEmitter.bodyObjectWithout(metadata, field)
            + "]}";
    }
}
