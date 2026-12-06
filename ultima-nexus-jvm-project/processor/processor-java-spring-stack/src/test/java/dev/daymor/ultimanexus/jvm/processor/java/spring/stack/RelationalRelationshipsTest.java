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
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.common.querying.SourceInverseRelationship;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalRelationships} and the way each relational output adapter hands its executor the
 * relationships a filter path may start at.
 *
 * <p>
 * A filter such as {@code branch.name} is answered by looking the related rows up through the related entity's own
 * output port, so an adapter that registers nothing leaves the path unresolved. The cases pin what is registered for
 * each kind of relationship, that a related entity serving no filtered read is left out, and that an entity reaching
 * through no relationship generates the executors it always did.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalRelationshipsTest {

    /** Source package of the entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity-level query annotation. */
    private static final String QUERYABLE = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The index of the inverse registration. */
    private static final int THIRD = 3;

    /** The related entity of the to-one relationship. */
    private static final String BRANCH_TYPE = "Branch";

    /** The related entity of the one-to-many relationship. */
    private static final String LINE_TYPE = "Line";

    /** The column the child rows and the join table carry the account in. */
    private static final String ACCOUNT_ID = "account_id";

    /** The name the child rows' to-one back to the account has. */
    private static final String ACCOUNT = "account";

    /** The lazily resolved port of the to-one's related entity. */
    private static final String PROVIDER = "ObjectProvider<BranchOutputPort> branchOutputPortProvider";

    /** The construction of the JDBC query executor. */
    private static final String NEW_JDBC_EXECUTOR = "new JdbcQueryExecutor<>(template, jdbcOperations";

    /** The lookup of the to-one's related rows. */
    private static final String RELATED_BRANCH = " PortRelatedRows.of(() -> branchOutputPortProvider.getObject()))";

    /** The qualified name of the entity contributing the inverse path. */
    private static final String STATEMENT_TYPE = PACKAGE_NAME + ".Statement";

    /** A path through the to-one whose related entity serves a filtered read. */
    private static final String BRANCH_NAME = "branch.name";

    /** A path through the to-one whose related entity serves none. */
    private static final String LEDGER_NAME = "ledger.name";

    /** The entity under test. */
    private static final String ACCOUNT_TYPE = "Account";

    /** The to-one whose related entity serves no filtered read. */
    private static final String LEDGER = "ledger";

    /** The related entity serving no filtered read. */
    private static final String LEDGER_TYPE = "Ledger";

    /** The to-one relationship. */
    private static final String BRANCH = "branch";

    /** The many-to-many relationship. */
    private static final String TAGS = "tags";

    /** The one-to-many relationship. */
    private static final String LINES = "lines";

    /** The inverse path another entity contributes. */
    private static final String STATEMENTS = "statements";

    /** The generated registry call every adapter that reaches through a relationship carries. */
    private static final String REGISTRY = "RelationshipFilters.builder().toOne(\"branch\")";

    @Test
    void shouldRegisterEachKindOfRelationshipThroughItsKey() {

        final RelationalRelationships relationships = relationships(OutputAdapterKind.JDBC);

        assertThat(relationships.registrations()).extracting(RelationalRelationships.Registration::name)
            .containsExactly(BRANCH, TAGS, LINES, STATEMENTS);
        assertThat(relationships.registrations().get(0)).isEqualTo(new RelationalRelationships.Registration(BRANCH,
            RelationalRelationships.Kind.TO_ONE, "", "", "", ClassName.get(PACKAGE_NAME, "BranchOutputPort")));
        assertThat(relationships.registrations().get(1))
            .isEqualTo(new RelationalRelationships.Registration(TAGS, RelationalRelationships.Kind.JOIN_TABLE,
                "account_tag", ACCOUNT_ID, "tag_id", ClassName.get(PACKAGE_NAME, "TagOutputPort")));
        assertThat(relationships.registrations().get(2))
            .isEqualTo(new RelationalRelationships.Registration(LINES, RelationalRelationships.Kind.INVERSE_KEY, "line",
                ACCOUNT_ID, "", ClassName.get(PACKAGE_NAME, "LineOutputPort")));
        assertThat(relationships.registrations().get(THIRD))
            .isEqualTo(new RelationalRelationships.Registration(STATEMENTS, RelationalRelationships.Kind.INVERSE_KEY,
                "statement", ACCOUNT_ID, "", ClassName.get(PACKAGE_NAME, "StatementOutputPort")));
    }

    @Test
    void shouldLeaveOutRelatedEntityThatServesNoFilteredRead() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.relating(OutputAdapterKind.JDBC,
            List.of(toOne(BRANCH, BRANCH_TYPE, true), toOne(LEDGER, LEDGER_TYPE, false)));

        final RelationalRelationships relationships
            = RelationalRelationships.of(metadata, query(List.of()), RelationalRelationships.Backend.JDBC);

        assertThat(relationships.registrations()).extracting(RelationalRelationships.Registration::name)
            .containsExactly(BRANCH);
    }

    @Test
    void shouldOfferPathsOnlyThroughRelationshipsWhoseTargetServesFilteredRead() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.relating(OutputAdapterKind.JDBC,
            List.of(toOne(BRANCH, BRANCH_TYPE, true), toOne(LEDGER, LEDGER_TYPE, false)));
        final List<QueryableProperty> paths
            = List.of(new QueryableProperty(BRANCH_NAME, ClassName.get(String.class), false, Set.of("EQ")),
                new QueryableProperty(LEDGER_NAME, ClassName.get(String.class), false, Set.of("EQ")));
        final QueryConfig config = new QueryConfig(PACKAGE_NAME, ACCOUNT_TYPE, paths, List.of(), List.of(), true, false,
            false, Set.of(), Set.of(), false, false, false);

        assertThat(BackendFilterShapes.servableOn(config, metadata).properties())
            .extracting(QueryableProperty::dottedPath)
            .containsExactly(BRANCH_NAME);
        assertThat(BackendFilterShapes.unservablePaths(config, metadata)).containsExactly(LEDGER_NAME);
    }

    @Test
    void shouldLeaveOutInverseWhoseOwnerServesNoFilteredRead() {

        final SourceInverseRelationship unfiltered
            = new SourceInverseRelationship(FakeSourceType.of(STATEMENT_TYPE, SourceShape.RECORD, List.of(), List.of()),
                ACCOUNT, STATEMENTS, SourceInverseRelationship.Cardinality.MANY_TO_ONE, false, true);
        final EntityMetadata metadata = SoftDeleteAdapterFixtures.relating(OutputAdapterKind.JDBC, List.of());

        assertThat(
            RelationalRelationships.of(metadata, query(List.of(unfiltered)), RelationalRelationships.Backend.JDBC)
                .isEmpty())
            .isTrue();
    }

    @Test
    void shouldRegisterNothingWhenTheEntityServesNoFilter() {

        final EntityMetadata metadata
            = SoftDeleteAdapterFixtures.relating(OutputAdapterKind.JDBC, List.of(toOne(BRANCH, BRANCH_TYPE, true)));

        assertThat(RelationalRelationships.of(metadata, QueryConfig.disabled(), RelationalRelationships.Backend.JDBC)
            .isEmpty()).isTrue();
    }

    @Test
    void shouldReadOwnedChildCollectionThroughItsBackReferenceOnJdbcAndThroughMappedByElsewhere() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.relating(OutputAdapterKind.JDBC, List
            .of(toMany(LINES, LINE_TYPE, RelationshipDescriptor.Type.ONE_TO_MANY, new Keys("", "owner", "parent"))));

        final RelationalRelationships jdbc
            = RelationalRelationships.of(metadata, query(List.of()), RelationalRelationships.Backend.JDBC);
        final RelationalRelationships jooq
            = RelationalRelationships.of(metadata, query(List.of()), RelationalRelationships.Backend.JOOQ);

        assertThat(jdbc.registrations().get(0).ownerColumn()).isEqualTo("parent_id");
        assertThat(jooq.registrations().get(0).ownerColumn()).isEqualTo("owner_id");
    }

    @Test
    void shouldWireTheJdbcExecutorsThroughTheRelatedPorts() {

        final String code = adapter(OutputAdapterKind.JDBC);

        assertThat(code).contains(PROVIDER)
            .contains(NEW_JDBC_EXECUTOR)
            .contains(", Criteria.empty(), " + REGISTRY)
            .contains(".joinTable(\"tags\", new RelationshipFilters.Link(\"account_tag\", \"account_id\", \"tag_id\"))")
            .contains(".inverseKey(\"lines\", \"line\", \"account_id\")")
            .contains(".inverseKey(\"statements\", \"statement\", \"account_id\")")
            .contains("JdbcRelationshipLookups.of(jdbcOperations, Map.ofEntries(Map.entry(\"branch\"," + RELATED_BRANCH)
            .contains(".resolving(" + REGISTRY);
    }

    @Test
    void shouldWireTheJooqExecutorThroughTheRelatedPorts() {

        final String code = adapter(OutputAdapterKind.JOOQ);

        assertThat(code).contains(PROVIDER)
            .contains(".resolving(JooqRelationships.of(" + REGISTRY)
            .contains("JooqRelationshipLookups.of(dsl, Map.ofEntries(Map.entry(\"branch\"," + RELATED_BRANCH);
    }

    @Test
    void shouldWireTheReactiveExecutorsThroughTheRelatedPorts() {

        final String code = adapter(OutputAdapterKind.R2DBC);

        assertThat(code).contains(PROVIDER)
            .contains(", Criteria.empty(), R2dbcRelationships.of(" + REGISTRY)
            .contains(
                "Map.entry(\"branch\", R2dbcRelationships.RelatedRows.of(() -> branchOutputPortProvider.getObject()))");
    }

    @Test
    void shouldGenerateThePlainExecutorsWhenNoRelationshipIsRegistered() {

        final EntityMetadata metadata = SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JDBC);

        final String code = new JdbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true,
            true, true, BulkConfig.disabled()).generate().get(1).toString();

        assertThat(code).contains(NEW_JDBC_EXECUTOR)
            .contains("AccountEntity.class)")
            .doesNotContain("RelationshipFilters")
            .doesNotContain("ObjectProvider");
    }

    private static String adapter(final OutputAdapterKind store) {

        final EntityMetadata metadata = metadata(store);
        final RelationalRelationships relationships = relationships(store);
        final List<JavaFile> files = switch (store) {

            case JDBC -> new JdbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true,
                true, BulkConfig.disabled(), relationships).generate();
            case JOOQ -> new JooqOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true,
                true, BulkConfig.disabled(), "com.example.jooq").relatingThrough(relationships).generate();
            default -> new R2dbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true,
                true, relationships).generate();
        };
        return files.get(1).toString();
    }

    private static RelationalRelationships relationships(final OutputAdapterKind store) {

        final RelationalRelationships.Backend backend = switch (store) {

            case JDBC -> RelationalRelationships.Backend.JDBC;
            case JOOQ -> RelationalRelationships.Backend.JOOQ;
            default -> RelationalRelationships.Backend.R2DBC;
        };
        return RelationalRelationships.of(metadata(store), query(List.of(inverse())), backend);
    }

    private static EntityMetadata metadata(final OutputAdapterKind store) {

        return SoftDeleteAdapterFixtures.relating(store,
            List.of(toOne(BRANCH, BRANCH_TYPE, true),
                toMany(TAGS, "Tag", RelationshipDescriptor.Type.MANY_TO_MANY, new Keys("", "", "")),
                toMany(LINES, LINE_TYPE, RelationshipDescriptor.Type.ONE_TO_MANY, new Keys("", "", ACCOUNT))));
    }

    private static SourceInverseRelationship inverse() {

        final FakeSourceType owner = FakeSourceType.of(STATEMENT_TYPE, SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of(QUERYABLE).with("filterable", true));
        return new SourceInverseRelationship(owner, ACCOUNT, STATEMENTS,
            SourceInverseRelationship.Cardinality.MANY_TO_ONE, false, true);
    }

    private static QueryConfig query(final List<SourceInverseRelationship> inverses) {

        final List<QueryableProperty> properties
            = List.of(new QueryableProperty("reference", ClassName.get(String.class), false, Set.of("EQ")));
        return new QueryConfig(PACKAGE_NAME, ACCOUNT_TYPE, properties, List.of(), inverses, true, false, false,
            Set.of(), Set.of(), false, false, false);
    }

    private static PropertyDescriptor toOne(final String name, final String target, final boolean filterable) {

        return property(name, target, RelationshipDescriptor.Type.MANY_TO_ONE, new Keys("", "", ""), filterable);
    }

    private static PropertyDescriptor toMany(
        final String name, final String target, final RelationshipDescriptor.Type type, final Keys keys) {

        return property(name, target, type, keys, true);
    }

    private static PropertyDescriptor property(
        final String name, final String target, final RelationshipDescriptor.Type type, final Keys keys,
        final boolean filterable) {

        final ClassName entity = ClassName.get(PACKAGE_NAME, target + "Entity");
        final RelationshipDescriptor relationship
            = new RelationshipDescriptor(new RelationshipKind(type, entity, ClassName.get(PACKAGE_NAME, target)),
                new RelationshipMapping(!keys.mappedBy().isEmpty(), keys.mappedBy(), keys.inverseField(), false, false,
                    List.of(), filterable),
                new RelationshipPersistence(false, List.of(), keys.joinColumn(), false), RelationshipCodegen.NONE);
        return new PropertyDescriptor(name, entity, List.of(), false, false, false, relationship);
    }

    /**
     * The names that decide which column a collection's child rows carry the owner in.
     *
     * @param joinColumn   the declared join column.
     * @param mappedBy     the child's to-one that points back.
     * @param inverseField the name of the inverse field.
     */
    private record Keys(String joinColumn, String mappedBy, String inverseField) {}
}
