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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GeneratedFilterRegistrar} covering the static-analysis
 * exemptions the generated peers require.
 *
 * <p>
 * These assert the emitted filter document rather than the accumulator, because
 * that document is what the merge step and SpotBugs actually read.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GeneratedFilterRegistrarTest {

    /** The filter fragment base name. */
    private static final String BASE_NAME = "generate-crud";

    /** The showcase entity source package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The showcase entity simple name. */
    private static final String ENTITY_NAME = "Product";

    /** The htmx rendering backend key. */
    private static final String HTMX = "htmx";

    /** The JDK package holding the id type. */
    private static final String JAVA_UTIL = "java.util";

    /** The id type simple name. */
    private static final String UUID = "UUID";

    /** The write-side DTO suffix. */
    private static final String REQUEST_SUFFIX = "Request";

    /** The read-side DTO suffix. */
    private static final String RESPONSE_SUFFIX = "Response";

    /** The partial-write DTO suffix. */
    private static final String PATCH_REQUEST_SUFFIX = "PatchRequest";

    /** The showcase entity's REST path. */
    private static final String API_PATH = "/products";

    /** The showcase entity's resource name. */
    private static final String RESOURCE_NAME = "product";

    /** The showcase entity is not part of a hierarchy. */
    private static final InheritanceInfo NO_INHERITANCE = new InheritanceInfo("NONE", "dtype", "");

    /** The entity's package and name as the filter escapes them, so an assertion matches the document. */
    private static final String ESCAPED_PREFIX = "com\\.example\\.Product";

    /** The generated htmx controller of the showcase entity. */
    private static final String HTMX_CONTROLLER = "com\\.example\\.frontend\\.ProductHtmxController";

    /** The generated view of the showcase entity. */
    private static final String VIEW = "com\\.example\\.frontend\\.ProductView";

    @Test
    void shouldExemptTheGeneratedHtmxControllerWhenTheEntityIsFrontendOnly() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        new GeneratedFilterRegistrar(writer).registerFrontendOnly(QueryConfig.disabled(), metadata(true));
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(emitted(environment)).contains(HTMX_CONTROLLER);
    }

    @Test
    void shouldExemptTheGeneratedViewWhenTheEntityIsFrontendOnly() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        new GeneratedFilterRegistrar(writer).registerFrontendOnly(QueryConfig.disabled(), metadata(true));
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(emitted(environment)).contains(VIEW);
    }

    @Test
    void shouldExemptNoFrontendControllerWhenTheEntityDeclaresNoFrontend() {

        // Arrange
        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter(BASE_NAME);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        new GeneratedFilterRegistrar(writer).registerFrontendOnly(QueryConfig.disabled(), metadata(false));
        writer.writeIfNotEmpty(environment);

        // Assert
        assertThat(emitted(environment)).doesNotContain(HTMX_CONTROLLER).doesNotContain(VIEW);
    }

    // The DTO records are the case this registrar was extended for: a generated record carrying a
    // collection has an accessor that hands back the list it was given, which SpotBugs reports as
    // EI_EXPOSE_REP against code the application never wrote. The existing fixture makes the DTO type
    // the entity type, so the branch returns early -- reverting the registration passed every test
    // here. This one exercises a SPLIT typology, where the records are physically distinct.
    @Test
    void shouldExemptTheGeneratedDtoRecordsSoAnApplicationIsNotAskedToFixThem() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final SpotBugsFilterWriter filterWriter = new SpotBugsFilterWriter(BASE_NAME);

        new GeneratedFilterRegistrar(filterWriter).register(QueryConfig.disabled(), ProjectionConfig.disabled(),
            splitDtoMetadata(), EmissionOptions.disabled());
        filterWriter.writeIfNotEmpty(environment);

        assertThat(emitted(environment)).as("a record the processor wrote is not the application's to fix")
            .contains(ESCAPED_PREFIX + REQUEST_SUFFIX)
            .contains(ESCAPED_PREFIX + RESPONSE_SUFFIX)
            .contains(ESCAPED_PREFIX + PATCH_REQUEST_SUFFIX);
    }

    private static EntityMetadata splitDtoMetadata() {

        final ClassName sourceType = ClassName.get(PACKAGE_NAME, ENTITY_NAME);
        final ClassName entityType = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity");
        final ClassName uuidType = ClassName.get(JAVA_UTIL, UUID);
        final DtoTypology typology = DtoTypology.split(ClassName.get(PACKAGE_NAME, ENTITY_NAME + REQUEST_SUFFIX),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + RESPONSE_SUFFIX),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + PATCH_REQUEST_SUFFIX),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Model"), ClassName.get(PACKAGE_NAME, ENTITY_NAME + "DtoMapper"),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + "EntityMapper"));
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, sourceType, entityType, typology)
            .idTypeInfo(uuidType, uuidType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), API_PATH)
            .persistence(RESOURCE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, NO_INHERITANCE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static String emitted(final FakeSourceEnvironment environment) {

        return String.join("", environment.recorded().writtenResources().values());
    }

    private static EntityMetadata metadata(final boolean frontend) {

        final FrontendDirective directive;

        if (frontend) {

            directive = FrontendDirective.of("", "CLIENT", List.of(HTMX), false, false);
        } else {

            directive = null;
        }
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final ClassName entityType = ClassName.get(PACKAGE_NAME, ENTITY_NAME);
        final ClassName uuidType = ClassName.get(JAVA_UTIL, UUID);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, entityType, entityType)
            .idTypeInfo(uuidType, uuidType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), API_PATH)
            .persistence(RESOURCE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, NO_INHERITANCE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
