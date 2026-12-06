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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UnfilteredWriteAccessMethods}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UnfilteredWriteAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Reminder";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "ReminderFT";

    /** The prefix-filterable {@code String} field. */
    private static final String TITLE = "title";

    /** The filtered-update outcome hook. */
    private static final String UPDATE_OUTCOME = "unfilteredUpdateOutcome";

    /** The filtered-patch outcome hook. */
    private static final String PATCH_OUTCOME = "unfilteredPatchOutcome";

    @ParameterizedTest(name = "{0} expects {1}")
    @CsvSource({
        "ENFORCE, REFUSED", "WARN, PERMITTED", "OFF, PERMITTED", "INHERIT, EITHER"
    })
    @DisplayName("Should expect the answer the entity's filter-required policy demands")
    void shouldExpectTheAnswerThePolicyDemands(final BulkSafety policy, final String outcome) {

        // Arrange
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        // Act
        UnfilteredWriteAccessMethods.addOutcomes(test, metadata(), flags(true, true), queryConfig(), policy);

        // Assert
        assertThat(test.methodSpecs).extracting(method -> method.name).containsExactly(UPDATE_OUTCOME, PATCH_OUTCOME);
        assertThat(test.methodSpecs)
            .allSatisfy(method -> assertThat(method.code.toString()).contains("UnfilteredWriteOutcome." + outcome));
    }

    @Test
    @DisplayName("Should emit the outcome of the filtered operations the entity serves only")
    void shouldEmitTheOutcomeOfTheServedOperationsOnly() {

        // Arrange
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        // Act
        UnfilteredWriteAccessMethods.addOutcomes(test, metadata(), flags(false, true), queryConfig(), BulkSafety.WARN);

        // Assert
        assertThat(test.methodSpecs).singleElement()
            .satisfies(method -> assertThat(method.name).isEqualTo(PATCH_OUTCOME));
    }

    @Test
    @DisplayName("Should mix in the unfiltered suite of each served filtered operation")
    void shouldMixInTheUnfilteredSuiteOfEachServedOperation() {

        // Act / Assert
        assertThat(UnfilteredWriteAccessMethods.interfaces(metadata(), flags(true, true), queryConfig()))
            .containsExactly(FtFactSuiteNames.FILTERED_UPDATE_UNFILTERED, FtFactSuiteNames.FILTERED_PATCH_UNFILTERED);
        assertThat(UnfilteredWriteAccessMethods.interfaces(metadata(), flags(false, true), queryConfig()))
            .containsExactly(FtFactSuiteNames.FILTERED_PATCH_UNFILTERED);
        assertThat(UnfilteredWriteAccessMethods.interfaces(metadata(), flags(false, false), queryConfig())).isEmpty();
    }

    private static QueryConfig queryConfig() {

        return QueryConfig.of(PACKAGE, SIMPLE_NAME, List.of(new QueryableProperty(TITLE, ClassName.get(String.class),
            false, Set.of(PropertyOperatorCategoriser.STARTS_WITH))));
    }

    private static EntityMetadata metadata() {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName reminder = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, reminder, reminder)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor(TITLE, ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/reminders")
            .persistence("reminder", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean filteredUpdate, final boolean filteredPatch) {

        return new ControllerSurfaceFlags(ControllerSurfaceFlags.Reads.NONE,
            new ControllerSurfaceFlags.Queries(true, false, false, false, true),
            new ControllerSurfaceFlags.Writes(true, false, false, false, false),
            new ControllerSurfaceFlags.Bulk(false, false, false, false, filteredUpdate, filteredPatch, false),
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
