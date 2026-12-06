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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationshipFilterPrecondition} verifying
 * the two diagnostics it emits: an ERROR when a singular
 * relationship requests {@code FIND} without filtering enabled, and
 * a WARNING when a singular relationship redundantly declares
 * {@code COUNT} or {@code EXISTS}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationshipFilterPreconditionTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Department";

    /** UUID class name for ID type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** Inheritance strategy used in test fixtures. */
    private static final String INHERITANCE_NONE = "NONE";

    /** Field name of the singular relationship under test. */
    private static final String COMPANY_FIELD = "company";

    /** Plain entity field name (non-relationship). */
    private static final String TITLE_FIELD = "title";

    /**
     * Inverse-side field name carried by the singular fixture; also
     * reused as the JPA table name for the entity persistence fixture
     * since both happen to spell the same literal.
     */
    private static final String DEPARTMENT_INVERSE_FIELD = "department";

    /** Plural inverse-side field name carried by the M2M fixture. */
    private static final String DEPARTMENTS_INVERSE_FIELD = "departments";

    /** REST resource path used by the API fixture. */
    private static final String DEPARTMENTS_PATH = "/departments";

    /** Source-record simple name targeted by the singular fixture. */
    private static final String COMPANY_SOURCE = "Company";

    private static FakeSourceType sourceType() {

        return FakeSourceType.of("com.example.Subject", SourceShape.RECORD, List.of(), List.of());
    }

    private static EntityMetadata metadataWith(final List<PropertyDescriptor> properties) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), DEPARTMENTS_PATH)
            .persistence(DEPARTMENT_INVERSE_FIELD, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static PropertyDescriptor singularRelationship(
        final RelationshipDescriptor.Type type, final RelationshipCodegen codegen) {

        final RelationshipDescriptor descriptor = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE_NAME, "CompanyEntity"),
                ClassName.get(PACKAGE_NAME, COMPANY_SOURCE)),
            new RelationshipMapping(false, "", DEPARTMENT_INVERSE_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), codegen);
        return new PropertyDescriptor(COMPANY_FIELD, ClassName.get(PACKAGE_NAME, COMPANY_SOURCE), List.of(), false,
            false, false, descriptor);
    }

    private static PropertyDescriptor pluralRelationship(final RelationshipCodegen codegen) {

        final RelationshipDescriptor descriptor = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(PACKAGE_NAME, "TagEntity"),
                ClassName.get(PACKAGE_NAME, "Tag")),
            new RelationshipMapping(false, "", DEPARTMENTS_INVERSE_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), codegen);
        return new PropertyDescriptor("tags", TypeName.OBJECT, List.of(), false, false, false, descriptor);
    }

    private static PropertyDescriptor scalar() {

        return new PropertyDescriptor(TITLE_FIELD, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static QueryConfig filterEnabled() {

        return new QueryConfig(PACKAGE_NAME, ENTITY_NAME, List.of(), List.of(), List.of(), true, false, false, Set.of(),
            Set.of(), false, false, false);
    }

    private static QueryConfig filterDisabled() {

        return QueryConfig.disabled();
    }

    @Nested
    class FindOnSingularRelationshipTests {

        @Test
        void shouldReportErrorWhenSingularFindWithoutFilter() {

            // Arrange
            final EntityMetadata metadata
                = metadataWith(List.of(singularRelationship(RelationshipDescriptor.Type.MANY_TO_ONE,
                    new RelationshipCodegen(true, false, false, false, false, false, true))));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterDisabled(), type, environment);

            // Assert
            assertThat(ok).isFalse();
            assertThat(environment.recorded().errors()).singleElement()
                .asString()
                .contains("requests FIND")
                .contains("@Queryable(filterable = true)");
        }

        @Test
        void shouldPassWhenSingularFindWithFilterEnabled() {

            // Arrange
            final EntityMetadata metadata
                = metadataWith(List.of(singularRelationship(RelationshipDescriptor.Type.MANY_TO_ONE,
                    new RelationshipCodegen(true, false, false, false, false, false, true))));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterEnabled(), type, environment);

            // Assert
            assertThat(ok).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }

        @Test
        void shouldPassWhenNoRelationshipReadFeatures() {

            // Arrange
            final EntityMetadata metadata = metadataWith(List.of(scalar()));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterDisabled(), type, environment);

            // Assert
            assertThat(ok).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }
    }

    @Nested
    class RedundantSingularFlagWarningTests {

        @Test
        void shouldWarnWhenSingularRelationshipDeclaresCount() {

            // Arrange
            final EntityMetadata metadata
                = metadataWith(List.of(singularRelationship(RelationshipDescriptor.Type.MANY_TO_ONE,
                    new RelationshipCodegen(true, true, false, false, false, false, true))));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterEnabled(), type, environment);

            // Assert
            assertThat(ok).isTrue();
            assertThat(environment.recorded().errors()).singleElement()
                .asString()
                .contains("singular and declares COUNT")
                .contains("@Queryable(count = true)")
                .contains("/count?company.id=");
        }

        @Test
        void shouldWarnWhenSingularRelationshipDeclaresExists() {

            // Arrange
            final EntityMetadata metadata
                = metadataWith(List.of(singularRelationship(RelationshipDescriptor.Type.ONE_TO_ONE,
                    new RelationshipCodegen(false, false, true, false, false, false, true))));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterEnabled(), type, environment);

            // Assert
            assertThat(ok).isTrue();
            assertThat(environment.recorded().errors()).singleElement()
                .asString()
                .contains("singular and declares EXISTS");
        }

        @Test
        void shouldWarnOnceWhenSingularRelationshipDeclaresCountAndExists() {

            // Arrange
            final EntityMetadata metadata
                = metadataWith(List.of(singularRelationship(RelationshipDescriptor.Type.MANY_TO_ONE,
                    new RelationshipCodegen(true, true, true, false, false, false, true))));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterEnabled(), type, environment);

            // Assert
            assertThat(ok).isTrue();
            assertThat(environment.recorded().errors()).singleElement()
                .asString()
                .contains("singular and declares COUNT / EXISTS");
        }

        @Test
        void shouldNotWarnWhenPluralRelationshipDeclaresCountOrExists() {

            // Arrange — plural M2M with COUNT + EXISTS is the legitimate case
            final EntityMetadata metadata = metadataWith(
                List.of(pluralRelationship(new RelationshipCodegen(true, true, true, true, false, false, true))));
            final FakeSourceType type = sourceType();
            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            // Act
            final boolean ok = RelationshipFilterPrecondition.check(metadata, filterEnabled(), type, environment);

            // Assert
            assertThat(ok).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }
    }
}
