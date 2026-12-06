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

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Mixes in the partial-failure suites of the body-driven bulk operations
 * ({@code FTBulkSavePartialFailureTest}, {@code FTBulkUpdatePartialFailureTest},
 * {@code FTBulkPatchPartialFailureTest}) when the generated mixed body is known
 * to fail at the database rather than in the domain model.
 *
 * <p>
 * Each suite's mixed body pairs a valid item with one whose first mutable
 * {@code String} field carries a value past the default {@code varchar(255)}
 * column width. That item yields the per-item failure behind a {@code 207}
 * Multi-Status only when nothing rejects it earlier, which holds when every
 * one of these is true:
 * </p>
 * <ul>
 * <li>the entity persists through JPA, whose bulk executor flushes and
 * catches each item on its own;</li>
 * <li>the field declares no Bean Validation bound ({@code @Size},
 * {@code @Pattern}) that refuses the value at request validation;</li>
 * <li>the field declares no {@code @Column} or {@code @Lob} that could widen
 * the column past the value;</li>
 * <li>the domain model declares no constructor of its own, which could throw
 * on the value before the executor runs.</li>
 * </ul>
 *
 * <p>
 * When any of them fails the partial-failure suites are not generated, and the
 * mixed bodies and counts they need are not emitted.
 * </p>
 *
 * {@snippet :
 *
 * BulkDeferredFailureAccessMethods.addAll(typeBuilder, metadata, flags, capabilities.guardedModel());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkDeferredFailureAccessMethods {

    /** Success count expected under lenient mixed bulk writes (one valid item). */
    private static final int MIXED_SUCCESS_COUNT = 1;

    /** Failure count expected under lenient mixed bulk writes (one over-width item). */
    private static final int MIXED_FAILURE_COUNT = 1;

    private BulkDeferredFailureAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the generated over-width mixed body fails at the
     * database for this entity.
     *
     * @param  metadata     the entity metadata
     * @param  guardedModel whether the domain model declares a constructor of
     *                      its own
     * @return              {@code true} when the partial-failure tests apply
     */
    static boolean deferredToPersistence(final EntityMetadata metadata, final boolean guardedModel) {

        if (guardedModel || !metadata.adapterPlan().hasJpaOutput()) {

            return false;
        }
        final String field = EmitterFields.firstMutableStringField(metadata);

        return field != null
            && metadata.properties()
                .stream()
                .filter(property -> field.equals(property.fieldName()))
                .findFirst()
                .map(BulkDeferredFailureAccessMethods::hasDefaultWidthColumn)
                .orElse(false);
    }

    /**
     * The partial-failure suites that apply to the entity.
     *
     * @param  metadata     the entity metadata
     * @param  flags        the resolved surface flags
     * @param  guardedModel whether the domain model declares a constructor of
     *                      its own
     * @param  asyncConfig  the entity's async-operation configuration
     * @return              the suites to mix in beside the bulk suites
     */
    static List<ClassName> interfaces(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final boolean guardedModel,
        final AsyncConfig asyncConfig) {

        final List<ClassName> suites = new ArrayList<>();

        if (!deferredToPersistence(metadata, guardedModel)) {

            return suites;
        }

        // An async bulk save answers 202 Accepted with no per-item result, so its suite is the async one and the
        // synchronous partial-failure contract is not asserted.
        if (BulkSaveAccessMethods.applies(metadata, flags) && !asyncConfig.isAsync(AsyncOperation.SAVE_ALL)) {

            suites.add(FtFactSuiteNames.BULK_SAVE_PARTIAL_FAILURE);
        }

        if (BulkUpdateAccessMethods.applies(metadata, flags)) {

            suites.add(FtFactSuiteNames.BULK_UPDATE_PARTIAL_FAILURE);
        }

        if (BulkPatchAccessMethods.applies(metadata, flags)) {

            suites.add(FtFactSuiteNames.BULK_PATCH_PARTIAL_FAILURE);
        }
        return suites;
    }

    /**
     * Adds the mixed bodies and the expected counts of each partial-failure suite that applies; otherwise leaves
     * the builder untouched.
     *
     * <p>
     * The three suites share the two-item, one-success, one-failure contract, so the counts are emitted once
     * however many of them are mixed in.
     * </p>
     *
     * @param typeBuilder  the FT class builder
     * @param metadata     the entity metadata
     * @param flags        the resolved surface flags
     * @param guardedModel whether the domain model declares a constructor of
     *                     its own
     * @param asyncConfig  the entity's async-operation configuration
     * @param target       where the rows the mixed bodies name are seeded
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final boolean guardedModel, final AsyncConfig asyncConfig, final SeedTarget target) {

        final List<ClassName> suites = interfaces(metadata, flags, guardedModel, asyncConfig);

        if (suites.isEmpty()) {

            return;
        }

        if (suites.contains(FtFactSuiteNames.BULK_SAVE_PARTIAL_FAILURE)) {

            BulkSaveAccessMethods.addMixedBody(typeBuilder, metadata, flags);
        }

        if (suites.contains(FtFactSuiteNames.BULK_UPDATE_PARTIAL_FAILURE)) {

            BulkUpdateAccessMethods.addMixedBody(typeBuilder, metadata, flags, target);
        }

        if (suites.contains(FtFactSuiteNames.BULK_PATCH_PARTIAL_FAILURE)) {

            BulkPatchAccessMethods.addMixedBody(typeBuilder, metadata, flags, target);
        }
        typeBuilder.addMethod(countMethod("getExpectedMixedSuccessCount", MIXED_SUCCESS_COUNT));
        typeBuilder.addMethod(countMethod("getExpectedMixedFailureCount", MIXED_FAILURE_COUNT));
    }

    private static boolean hasDefaultWidthColumn(final PropertyDescriptor property) {

        final FieldConstraints constraints = FieldConstraints.of(property);

        return constraints.maximumLength() == null
            && constraints.pattern() == null
            && !AnnotationSpecs.containsAnnotation(property.annotations(), SpringTestClassNames.JPA_COLUMN)
            && !AnnotationSpecs.containsAnnotation(property.annotations(), SpringTestClassNames.JPA_LOB);
    }

    private static MethodSpec countMethod(final String name, final int value) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $L", value)
            .build();
    }
}
