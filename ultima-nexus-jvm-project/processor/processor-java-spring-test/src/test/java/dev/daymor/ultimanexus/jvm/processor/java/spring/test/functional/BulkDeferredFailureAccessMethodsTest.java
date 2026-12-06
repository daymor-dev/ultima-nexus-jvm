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

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BulkDeferredFailureAccessMethods}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkDeferredFailureAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Company";

    /** The generated FT's simple name. */
    private static final String FT_NAME = "CompanyFT";

    /** The over-filled field. */
    private static final String NAME = "name";

    /** The bulk-save mixed body the partial-failure suite sends. */
    private static final String SAVE_BODY = "getMixedBulkSaveBody";

    /** The bulk-update mixed body the partial-failure suite sends. */
    private static final String UPDATE_BODY = "createMixedBulkUpdateBody";

    /** The bulk-patch mixed body the partial-failure suite sends. */
    private static final String PATCH_BODY = "createMixedBulkPatchBody";

    /** The expected success count shared by the partial-failure suites. */
    private static final String SUCCESS_COUNT = "getExpectedMixedSuccessCount";

    /** The expected failure count shared by the partial-failure suites. */
    private static final String FAILURE_COUNT = "getExpectedMixedFailureCount";

    /** A length bound narrower than the default column. */
    private static final int SIZE_MAX = 80;

    /** A column width wider than the over-width value. */
    private static final int WIDE_COLUMN = 1000;

    /** Bean Validation {@code @Size}. */
    private static final ClassName SIZE = ClassName.get("jakarta.validation.constraints", "Size");

    @Test
    @DisplayName("Should mix in every partial-failure suite when nothing rejects the value before the database")
    void shouldMixInEverySuiteWhenOverWidthValueReachesDatabase() {

        // Arrange
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final EntityMetadata metadata = metadata(List.of(), AdapterPlan.DEFAULT);

        // Act
        BulkDeferredFailureAccessMethods.addAll(test, metadata, bulkFlags(), false, AsyncConfig.disabled(),
            target(metadata));
        final List<ClassName> suites
            = BulkDeferredFailureAccessMethods.interfaces(metadata, bulkFlags(), false, AsyncConfig.disabled());

        // Assert
        assertThat(suites).containsExactly(FtFactSuiteNames.BULK_SAVE_PARTIAL_FAILURE,
            FtFactSuiteNames.BULK_UPDATE_PARTIAL_FAILURE, FtFactSuiteNames.BULK_PATCH_PARTIAL_FAILURE);
        assertThat(test.methodSpecs).extracting(method -> method.name)
            .containsExactlyInAnyOrder(SAVE_BODY, UPDATE_BODY, PATCH_BODY, SUCCESS_COUNT, FAILURE_COUNT);
    }

    @Test
    @DisplayName("Should emit the expected counts once however many partial-failure suites are mixed in")
    void shouldEmitTheCountsOnce() {

        // Arrange
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        // Act
        final EntityMetadata metadata = metadata(List.of(), AdapterPlan.DEFAULT);
        BulkDeferredFailureAccessMethods.addAll(test, metadata, bulkFlags(), false, AsyncConfig.disabled(),
            target(metadata));

        // Assert
        assertThat(test.methodSpecs).extracting(method -> method.name).filteredOn(SUCCESS_COUNT::equals).hasSize(1);
        assertThat(test.methodSpecs).extracting(method -> method.name).filteredOn(FAILURE_COUNT::equals).hasSize(1);
    }

    @Test
    @DisplayName("Should leave the synchronous bulk-save partial failure out when the save is asynchronous")
    void shouldLeaveOutBulkSaveSuiteWhenSaveIsAsync() {

        // Arrange
        final AsyncConfig async
            = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE_ALL), AsyncConfig.disabled().mode());
        final EntityMetadata metadata = metadata(List.of(), AdapterPlan.DEFAULT);
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);

        // Act
        final List<ClassName> suites = BulkDeferredFailureAccessMethods.interfaces(metadata, bulkFlags(), false, async);
        BulkDeferredFailureAccessMethods.addAll(test, metadata, bulkFlags(), false, async, target(metadata));

        // Assert
        assertThat(suites).doesNotContain(FtFactSuiteNames.BULK_SAVE_PARTIAL_FAILURE);
        assertThat(test.methodSpecs).extracting(method -> method.name).doesNotContain(SAVE_BODY);
    }

    @Test
    @DisplayName("Should mix in no partial-failure suite when the domain model declares a constructor of its own")
    void shouldMixInNothingWhenModelDeclaresConstructor() {

        // Arrange
        final TypeSpec.Builder test = TypeSpec.classBuilder(FT_NAME);
        final EntityMetadata metadata = metadata(List.of(), AdapterPlan.DEFAULT);

        // Act
        BulkDeferredFailureAccessMethods.addAll(test, metadata, bulkFlags(), true, AsyncConfig.disabled(),
            target(metadata));

        // Assert
        assertThat(test.methodSpecs).isEmpty();
        assertThat(BulkDeferredFailureAccessMethods.interfaces(metadata, bulkFlags(), true, AsyncConfig.disabled()))
            .isEmpty();
    }

    @Test
    @DisplayName("Should keep the hooks off when the field declares a length bound")
    void shouldEmitNothingWhenFieldDeclaresSize() {

        // Arrange
        final AnnotationSpec size = AnnotationSpec.builder(SIZE).addMember("max", "$L", SIZE_MAX).build();
        final EntityMetadata metadata = metadata(List.of(size), AdapterPlan.DEFAULT);

        // Act
        final boolean deferred = BulkDeferredFailureAccessMethods.deferredToPersistence(metadata, false);

        // Assert
        assertThat(deferred).isFalse();
    }

    @Test
    @DisplayName("Should keep the hooks off when the field declares its own column mapping")
    void shouldEmitNothingWhenFieldDeclaresColumn() {

        // Arrange
        final AnnotationSpec column
            = AnnotationSpec.builder(SpringTestClassNames.JPA_COLUMN).addMember("length", "$L", WIDE_COLUMN).build();
        final EntityMetadata metadata = metadata(List.of(column), AdapterPlan.DEFAULT);

        // Act
        final boolean deferred = BulkDeferredFailureAccessMethods.deferredToPersistence(metadata, false);

        // Assert
        assertThat(deferred).isFalse();
    }

    @Test
    @DisplayName("Should keep the hooks off when the entity does not persist through JPA")
    void shouldEmitNothingWhenEntityPersistsThroughJooq() {

        // Arrange
        final AdapterPlan jooq = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ));
        final EntityMetadata metadata = metadata(List.of(), jooq);

        // Act
        final boolean deferred = BulkDeferredFailureAccessMethods.deferredToPersistence(metadata, false);

        // Assert
        assertThat(deferred).isFalse();
    }

    private static EntityMetadata metadata(final List<AnnotationSpec> nameAnnotations, final AdapterPlan plan) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName company = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, company, company)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(
                new PropertyDescriptor(NAME, ClassName.get(String.class), nameAnnotations, false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static ControllerSurfaceFlags bulkFlags() {

        return new ControllerSurfaceFlags(ControllerSurfaceFlags.Reads.NONE, ControllerSurfaceFlags.Queries.NONE,
            new ControllerSurfaceFlags.Writes(true, false, false, false, false),
            new ControllerSurfaceFlags.Bulk(true, true, true, false, false, false, false),
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }

    private static SeedTarget target(final EntityMetadata metadata) {

        return new SeedTarget(FtStoreSeeding.of(metadata, PACKAGE), false);
    }
}
