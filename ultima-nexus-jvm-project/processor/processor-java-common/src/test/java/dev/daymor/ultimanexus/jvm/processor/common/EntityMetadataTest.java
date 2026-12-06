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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityMetadata} verifying defensive copying,
 * helper methods, and record semantics.
 *
 * @author Malcolm Roz\u00e9
 * @since  0.9.0
 */
class EntityMetadataTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Company";

    /** UUID type for ID. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** No-inheritance constant. */
    private static final String NONE = "NONE";

    /** Generated JPA entity class name. */
    private static final String COMPANY_ENTITY = "CompanyEntity";

    /** REST endpoint path for companies. */
    private static final String PATH_COMPANIES = "/companies";

    /** Lowercase entity name used as resource identifier. */
    private static final String RESOURCE_COMPANY = "company";

    /** Discriminator column name for inheritance. */
    private static final String DTYPE = "dtype";

    /** Parent entity simple name used in hierarchy tests. */
    private static final String PARENT_ENTITY = "ParentEntity";

    /** Single-table inheritance strategy name. */
    private static final String SINGLE_TABLE = "SINGLE_TABLE";

    private static EntityMetadata createMetadata(
        final List<PropertyDescriptor> props, final List<CustomDependency> deps,
        final List<EmbeddableTypeInfo> embeddables) {

        return baseBuilder().propertyCatalog(props, embeddables)
            .baseTypeInfo(new BaseTypeInfo(null, false, deps))
            .build();
    }

    private static EntityMetadataBuilder baseBuilder() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, COMPANY_ENTITY))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), PATH_COMPANIES)
            .persistence(RESOURCE_COMPANY, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(NONE, DTYPE, ""), PersistenceConfig.EMPTY);
    }

    @Nested
    class DefensiveCopyTests {

        @Test
        void shouldDefensivelyCopyPropertiesList() {

            // Arrange
            final List<PropertyDescriptor> mutableProps = new ArrayList<>();
            mutableProps
                .add(new PropertyDescriptor("name", TypeName.get(String.class), List.of(), false, false, false, null));

            // Act
            final EntityMetadata metadata = createMetadata(mutableProps, List.of(), List.of());
            mutableProps.clear();

            // Assert
            assertThat(metadata.properties()).hasSize(1);
        }

        @Test
        void shouldDefensivelyCopyCustomDependenciesList() {

            // Arrange
            final List<CustomDependency> mutableDeps = new ArrayList<>();
            mutableDeps.add(new CustomDependency(ClassName.get(PACKAGE_NAME, "SearchService"), "search", "getSearch"));

            // Act
            final EntityMetadata metadata = createMetadata(List.of(), mutableDeps, List.of());
            mutableDeps.clear();

            // Assert
            assertThat(metadata.customDependencies()).hasSize(1);
        }

        @Test
        void shouldDefensivelyCopyEmbeddableTypesList() {

            // Arrange
            final List<EmbeddableTypeInfo> mutableTypes = new ArrayList<>();
            mutableTypes.add(new EmbeddableTypeInfo(ClassName.get(PACKAGE_NAME, "AddressEmbeddable"),
                ClassName.get(PACKAGE_NAME, "Address"), List.of(), List.of(), false, List.of(), "address",
                GetterNames.OwnerShape.BEAN));

            // Act
            final EntityMetadata metadata = createMetadata(List.of(), List.of(), mutableTypes);
            mutableTypes.clear();

            // Assert
            assertThat(metadata.embeddableTypes()).hasSize(1);
        }
    }

    @Nested
    class HelperMethodTests {

        @Test
        void shouldReturnFalseForHasBaseTypeWhenNull() {

            final EntityMetadata metadata = createMetadata(List.of(), List.of(), List.of());
            assertThat(metadata.hasBaseType()).isFalse();
        }

        @Test
        void shouldReturnTrueForHasBaseTypeWhenSet() {

            final EntityMetadata metadata = baseBuilder()
                .baseTypeInfo(new BaseTypeInfo(ClassName.get(PACKAGE_NAME, "CompanyService"), true, List.of()))
                .build();
            assertThat(metadata.hasBaseType()).isTrue();
        }

        @Test
        void shouldReturnFalseForHasParentEntityWhenNull() {

            final EntityMetadata metadata = createMetadata(List.of(), List.of(), List.of());
            assertThat(metadata.hasParentEntity()).isFalse();
        }

        @Test
        void shouldReturnTrueForHasParentEntityWhenSet() {

            final EntityMetadata metadata = baseBuilder()
                .parent(new ParentLink(ClassName.get(PACKAGE_NAME, PARENT_ENTITY), SINGLE_TABLE, List.of()))
                .build();
            assertThat(metadata.hasParentEntity()).isTrue();
        }
    }

    @Nested
    class DtoContextAndHierarchyTests {

        @Test
        void shouldDefaultDtoContextWhenUnset() {

            final EntityMetadata metadata = createMetadata(List.of(), List.of(), List.of());

            assertThat(metadata.dtoContext()).isEqualTo(DtoContext.DEFAULT);
        }

        @Test
        void shouldRetainSuppliedDtoContext() {

            final DtoContext context = new DtoContext(
                new DtoConfig(DtoConfig.Mode.SINGLE, DtoConfig.UserSuppliedClasses.NONE, ValidationGroupsConfig.NONE),
                DtoNamingConfig.DEFAULT, SecurityConfig.disabled(), ObservedConfig.disabled(), LoggedConfig.disabled(),
                CachedConfig.disabled(), EventsConfig.disabled());

            final EntityMetadata metadata = baseBuilder().dtoContext(context).build();

            assertThat(metadata.dtoContext()).isSameAs(context);
        }

        @Test
        void shouldExposeBaseTypeAndParentThroughTypeHierarchy() {

            final BaseTypeInfo base = new BaseTypeInfo(ClassName.get(PACKAGE_NAME, "Auditable"), true, List.of());
            final ParentLink parent
                = new ParentLink(ClassName.get(PACKAGE_NAME, PARENT_ENTITY), SINGLE_TABLE, List.of());

            final EntityMetadata metadata = baseBuilder().baseTypeInfo(base).parent(parent).build();

            assertThat(metadata.typeHierarchy().baseTypeInfo()).isSameAs(base);
            assertThat(metadata.typeHierarchy().parent()).isSameAs(parent);
            assertThat(metadata.hasBaseType()).isTrue();
            assertThat(metadata.hasParentEntity()).isTrue();
        }
    }
}
