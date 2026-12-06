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

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Selects the suites asserting how a filtered update or patch without a filter predicate is answered, and tells
 * each the outcome the entity's {@code @Bulk(filterRequiredPolicy)} demands.
 *
 * {@snippet :
 *
 * UnfilteredWriteAccessMethods.addOutcomes(typeBuilder, metadata, flags, queryConfig, BulkSafety.ENFORCE);
 * }
 *
 * @author Malcolm Rozé
 * @see    FilteredWriteAccessMethods
 * @since  0.9.0
 */
final class UnfilteredWriteAccessMethods {

    private UnfilteredWriteAccessMethods() {

        // Not instantiable
    }

    /**
     * The suites asserting how a filtered update or patch without a filter predicate is answered.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @return             the suites to mix in beside the filtered-write suites
     */
    static List<ClassName> interfaces(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final List<ClassName> suites = new ArrayList<>();

        if (!FilteredWriteAccessMethods.applies(metadata, flags, queryConfig)) {

            return suites;
        }

        if (FilteredWriteAccessMethods.updateApplies(metadata, flags, queryConfig)) {

            suites.add(FtFactSuiteNames.FILTERED_UPDATE_UNFILTERED);
        }

        if (FilteredWriteAccessMethods.patchApplies(metadata, flags, queryConfig)) {

            suites.add(FtFactSuiteNames.FILTERED_PATCH_UNFILTERED);
        }
        return suites;
    }

    /**
     * Adds the {@code unfilteredUpdateOutcome()} and {@code unfilteredPatchOutcome()} overrides the unfiltered
     * suites assert, carrying the entity's resolved {@code @Bulk(filterRequiredPolicy)}.
     *
     * <p>
     * {@link BulkSafety#ENFORCE} refuses an unfiltered write with 422; {@link BulkSafety#WARN} and
     * {@link BulkSafety#OFF} apply it to every row. {@link BulkSafety#INHERIT} defers to the policy the
     * application is configured with, which the entity cannot tell, so the suite accepts either answer and
     * checks that a write is never half-applied.
     * </p>
     *
     * @param typeBuilder          the FT class builder
     * @param metadata             the entity metadata
     * @param flags                the resolved surface flags
     * @param queryConfig          the resolved query block
     * @param filterRequiredPolicy the entity's resolved
     *                             {@code @Bulk(filterRequiredPolicy)}
     */
    static void addOutcomes(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final BulkSafety filterRequiredPolicy) {

        if (!FilteredWriteAccessMethods.applies(metadata, flags, queryConfig)) {

            return;
        }

        if (FilteredWriteAccessMethods.updateApplies(metadata, flags, queryConfig)) {

            typeBuilder.addMethod(outcomeMethod("unfilteredUpdateOutcome", filterRequiredPolicy));
        }

        if (FilteredWriteAccessMethods.patchApplies(metadata, flags, queryConfig)) {

            typeBuilder.addMethod(outcomeMethod("unfilteredPatchOutcome", filterRequiredPolicy));
        }
    }

    private static MethodSpec outcomeMethod(final String name, final BulkSafety filterRequiredPolicy) {

        final String outcome = switch (filterRequiredPolicy) {

            case ENFORCE -> "REFUSED";
            case WARN, OFF -> "PERMITTED";
            case INHERIT -> "EITHER";
        };
        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(FtFactSuiteNames.UNFILTERED_WRITE_OUTCOME)
            .addStatement("return $T.$L", FtFactSuiteNames.UNFILTERED_WRITE_OUTCOME, outcome)
            .build();
    }
}
