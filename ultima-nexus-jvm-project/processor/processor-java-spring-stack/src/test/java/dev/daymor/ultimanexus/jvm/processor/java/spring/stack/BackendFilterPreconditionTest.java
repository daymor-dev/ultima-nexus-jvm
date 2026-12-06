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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BackendFilterPrecondition} verifying that a criterion
 * the reactive relational store cannot render is reported only when the author
 * asked for it by name.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BackendFilterPreconditionTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Tag";

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = PACKAGE_NAME + "." + ENTITY_NAME;

    /** The row-local property every backend can filter. */
    private static final String NAME = "name";

    /** The collection property a join-less store cannot filter. */
    private static final String TRACKS = "tracks";

    /** The declared type of the row-local property. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The declared type of the collection property. */
    private static final String SET_TYPE = "java.util.Set";

    /** The per-property filter annotation. */
    private static final String FILTER_FQN = "dev.daymor.ultimanexus.jvm.annotation.Filter";

    /** The entity-level query annotation. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The UUID id type the entity declares. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldStaySilentWhenTheCollectionIsFilterableOnlyThroughTheBlanketOptIn() {

        // Arrange
        final FakeSourceType type = FakeSourceType.withProperties(SUBJECT_FQN, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(NAME, STRING_TYPE), FakeSourceProperty.of(TRACKS, SET_TYPE)), List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean ok = BackendFilterPrecondition.check(r2dbcMetadata(), filterable(), type, environment);

        // Assert
        assertThat(ok).isTrue();
        assertThat(environment.recorded().notes()).isEmpty();
    }

    @Test
    void shouldReportTheCollectionWhenItCarriesFilter() {

        // Arrange
        final FakeSourceType type = FakeSourceType.withProperties(SUBJECT_FQN, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(NAME, STRING_TYPE),
                FakeSourceProperty.of(TRACKS, SET_TYPE).withAnnotation(FakeSourceAnnotation.of(FILTER_FQN))),
            List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean ok = BackendFilterPrecondition.check(r2dbcMetadata(), filterable(), type, environment);

        // Assert
        assertThat(ok).isTrue();
        assertThat(environment.recorded().notes()).singleElement()
            .asString()
            .contains(TRACKS)
            .doesNotContain(NAME + ",");
    }

    @Test
    void shouldReportTheCollectionWhenTheWhitelistNamesIt() {

        // Arrange
        final FakeSourceType type = FakeSourceType
            .withProperties(SUBJECT_FQN, SourceShape.RECORD,
                List.of(FakeSourceProperty.of(NAME, STRING_TYPE), FakeSourceProperty.of(TRACKS, SET_TYPE)), List.of())
            .withAnnotation(FakeSourceAnnotation.of(QUERYABLE_FQN)
                .with("fields", FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.FilterableFields")
                    .with("include", List.of(NAME, TRACKS))));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean ok = BackendFilterPrecondition.check(r2dbcMetadata(), filterable(), type, environment);

        // Assert
        assertThat(ok).isTrue();
        assertThat(environment.recorded().notes()).singleElement().asString().contains(TRACKS);
    }

    // Spring Data JDBC renders a criterion on the table it reads, exactly like R2DBC, so the same request is inert.
    @Test
    void shouldReportTheCollectionWhenTheStoreIsJdbc() {

        // Arrange
        final FakeSourceType type = FakeSourceType.withProperties(SUBJECT_FQN, SourceShape.RECORD,
            List.of(FakeSourceProperty.of(NAME, STRING_TYPE),
                FakeSourceProperty.of(TRACKS, SET_TYPE).withAnnotation(FakeSourceAnnotation.of(FILTER_FQN))),
            List.of());
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        BackendFilterPrecondition.check(metadata(OutputAdapterKind.JDBC, InputAdapterKind.REST), filterable(), type,
            environment);

        // Assert
        assertThat(environment.recorded().notes()).singleElement().asString().contains("@PersistJdbc").contains(TRACKS);
    }

    private static QueryConfig filterable() {

        final List<QueryableProperty> properties
            = List.of(new QueryableProperty(NAME, ClassName.get(String.class), false, Set.of("EQ")),
                new QueryableProperty(TRACKS + ".id", UUID_TYPE, false, Set.of("EQ"),
                    QueryableProperty.ShapeKind.COLLECTION_ELEMENT));
        return new QueryConfig(PACKAGE_NAME, ENTITY_NAME, properties, List.of(), List.of(), true, false, false,
            Set.of(), Set.of(), false, false, false);
    }

    private static EntityMetadata r2dbcMetadata() {

        return metadata(OutputAdapterKind.R2DBC, InputAdapterKind.REACTIVE_REST);
    }

    private static EntityMetadata metadata(final OutputAdapterKind store, final InputAdapterKind transport) {

        final TypeName idType = UUID_TYPE;
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(transport), EnumSet.of(store),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/tags")
            .persistence("tag", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
