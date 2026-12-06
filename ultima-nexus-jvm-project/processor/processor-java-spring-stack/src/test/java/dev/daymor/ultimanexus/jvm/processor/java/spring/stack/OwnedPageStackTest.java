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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcWireShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that an owned entity that declares no {@code @Queryable} still has its page read narrowed to the caller's
 * rows, on every store.
 *
 * <p>
 * A page read takes no predicate unless it goes through the filter chain, so an owned entity that served a page
 * without the chain either failed to compile (its persistence adapter needs the ownership bean only the chain
 * emitted) or, once the bean was emitted on its own, returned every owner's rows. The assertions pin both halves:
 * the bean is emitted whatever else is, and a page is served through the chain whenever the entity is owned.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnedPageStackTest {

    /** The write and lookup operations every fixture declares. */
    private static final List<String> LOOKUP = List.of("SAVE", "FIND_BY_ID", "DELETE_BY_ID");

    /** The operations of the issue: a page and a lookup, no count, no aggregate. */
    private static final CrudOperationSet PAGE_AND_LOOKUP = operations("FIND_ALL");

    /** The operations of an owned entity that serves no page at all. */
    private static final CrudOperationSet LOOKUP_ONLY = operations();

    /** The generated repository's simple name. */
    private static final String REPOSITORY = "AccountRepository";

    /** The plain find-all fragment a repository extends when nothing narrows its page. */
    private static final String PLAIN_FIND_ALL = "RepositoryFindAll<";

    /** The processor name written to {@code @Generated}. */
    private static final String PROCESSOR = OwnershipAdapterFixtures.PROCESSOR_NAME;

    /** The ownership bean as the SpotBugs filter document escapes it. */
    private static final String ESCAPED_SPEC = "com\\.example\\.AccountOwnershipSpec";

    /** The generated ownership bean's simple name. */
    private static final String OWNERSHIP_SPEC = "AccountOwnershipSpec";

    /** The generated specification utility only the filter chain emits. */
    private static final String SPECIFICATIONS = "AccountSpecifications";

    @Test
    void shouldServeTheOwnedPageThroughTheFilterChainOnEveryStoreThatNarrowsItThere() {

        for (final OutputAdapterKind store: List.of(OutputAdapterKind.JPA, OutputAdapterKind.JDBC,
            OutputAdapterKind.JOOQ)) {

            final QuerySurfaces surfaces = QuerySurfaces
                .of(OwnershipAdapterFixtures.ownedMetadata(store, PAGE_AND_LOOKUP), QueryConfig.disabled());

            assertThat(surfaces.filtered()).as(store.name()).isTrue();
            assertThat(surfaces.counted()).as(store.name()).isFalse();
        }
    }

    // The reactive stack narrows its page in its own owned find-all port, which is filtered by definition, and is
    // not routed through the chain.
    @Test
    void shouldLeaveTheReactiveStackToItsOwnedFindAllPort() {

        final QuerySurfaces surfaces = QuerySurfaces.of(
            OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.R2DBC, PAGE_AND_LOOKUP), QueryConfig.disabled());

        assertThat(surfaces.filtered()).isFalse();
    }

    @Test
    void shouldAddNoChainToAnOwnedEntityThatServesNoPage() {

        final QuerySurfaces surfaces = QuerySurfaces
            .of(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, LOOKUP_ONLY), QueryConfig.disabled());

        assertThat(surfaces.filtered()).isFalse();
    }

    @Test
    void shouldAddNoChainToUnownedEntityServingPage() {

        final QuerySurfaces surfaces = QuerySurfaces
            .of(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JPA, PAGE_AND_LOOKUP), QueryConfig.disabled());

        assertThat(surfaces.filtered()).isFalse();
    }

    @Test
    void shouldExtendTheFilteredRepositoryForTheOwnedPageOfJpaEntity() {

        final Map<String, String> files
            = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, PAGE_AND_LOOKUP));

        assertThat(files).containsKeys(OWNERSHIP_SPEC, SPECIFICATIONS, "AccountCustomSpecResolver");
        assertThat(files.get(REPOSITORY)).contains("RepositoryFindAllFiltered<UUID, AccountEntity>")
            .contains("Specification<AccountEntity> customSpec()")
            .contains("AccountOwnershipSpec.resolveOwnershipSpec()")
            .doesNotContain(PLAIN_FIND_ALL);
    }

    @Test
    void shouldEmitTheOwnershipBeanForEveryStoreWhateverTheOperations() {

        for (final OutputAdapterKind store: List.of(OutputAdapterKind.JPA, OutputAdapterKind.JDBC,
            OutputAdapterKind.JOOQ)) {

            assertThat(generate(OwnershipAdapterFixtures.ownedMetadata(store, PAGE_AND_LOOKUP)))
                .as(store + " with a page")
                .containsKey(OWNERSHIP_SPEC);
            assertThat(generate(OwnershipAdapterFixtures.ownedMetadata(store, LOOKUP_ONLY)))
                .as(store + " without a page")
                .containsKey(OWNERSHIP_SPEC);
        }
    }

    // The adapter of an owned JPA entity reads its rows through the bean, so the bean is what the lookup-only entity
    // needs; the chain is not, and emitting it would publish a page nothing asked for.
    @Test
    void shouldEmitTheBeanButNoChainForAnOwnedJpaEntityThatServesNoPage() {

        final Map<String, String> files
            = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, LOOKUP_ONLY));

        assertThat(files).containsKey(OWNERSHIP_SPEC).doesNotContainKey(SPECIFICATIONS);
        assertThat(files.get("AccountPersistenceAdapter")).contains("AccountOwnershipSpec ownership");
    }

    @Test
    void shouldEmitNeitherBeanNorChainForAnUnownedEntity() {

        final Map<String, String> files
            = generate(OwnershipAdapterFixtures.metadata(OutputAdapterKind.JPA, PAGE_AND_LOOKUP));

        assertThat(files).doesNotContainKey(OWNERSHIP_SPEC).doesNotContainKey(SPECIFICATIONS);
        assertThat(files.get(REPOSITORY)).contains(PLAIN_FIND_ALL);
    }

    @Test
    void shouldEmitTheFilterRequestRecordTheOwnedPageBinds() {

        final Map<String, String> records = QueryRecordSourceRenderer.render(QueryConfig.disabled(),
            OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, PAGE_AND_LOOKUP), PROCESSOR);

        assertThat(records).containsOnlyKeys("com.example.AccountFilterRequest");
    }

    @Test
    void shouldEmitNoRecordForAnOwnedEntityThatServesNoPage() {

        assertThat(QueryRecordSourceRenderer.render(QueryConfig.disabled(),
            OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, LOOKUP_ONLY), PROCESSOR)).isEmpty();
    }

    // The owned-page configuration carries the chain only: a client must not gain a count route or a projection
    // route for an entity that declared neither.
    @Test
    void shouldPublishNoCountNorProjectionRouteForTheOwnedPage() {

        final Map<String, String> files
            = generate(OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, PAGE_AND_LOOKUP));

        assertThat(files.get("AccountController")).doesNotContain("OnTheFlyProjected")
            .doesNotContain("MvcControllerCount")
            .contains("MvcControllerFindAllFiltered");
        assertThat(files.get(REPOSITORY)).doesNotContain("RepositoryCountFiltered");
    }

    // The bean is a static holder the repository reaches without an injected bean, which static analysis reads as a
    // write to a static from an instance method; the exemption must not depend on the entity declaring a query surface.
    @Test
    void shouldExemptTheOwnershipBeanWhetherOrNotTheEntityServesPage() {

        assertThat(exemptions(PAGE_AND_LOOKUP)).as("with a page").contains(ESCAPED_SPEC);
        assertThat(exemptions(LOOKUP_ONLY)).as("without a page").contains(ESCAPED_SPEC);
    }

    private static String exemptions(final CrudOperationSet operations) {

        final SpotBugsFilterWriter writer = new SpotBugsFilterWriter("generate-crud");
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        new GeneratedFilterRegistrar(writer).register(QueryConfig.disabled(), ProjectionConfig.disabled(),
            OwnershipAdapterFixtures.ownedMetadata(OutputAdapterKind.JPA, operations), EmissionOptions.disabled());
        writer.writeIfNotEmpty(environment);
        return String.join("", environment.recorded().writtenResources().values());
    }

    private static CrudOperationSet operations(final String... page) {

        final List<String> names = new ArrayList<>(LOOKUP);

        names.addAll(List.of(page));
        return CrudOperationSet.of(names.toArray(String[]::new));
    }

    private static Map<String, String> generate(final EntityMetadata metadata) {

        final List<JavaFile> sink = new ArrayList<>();

        new StackGenerators(metadata, PROCESSOR, QueryConfig.disabled(), BulkConfig.disabled(),
            EmissionOptions.disabled(), ProjectionConfig.disabled(), PersistPhase.FULL, Set.of(), "com.example.jooq",
            GrpcWireShape.entity(), null).appendTo(sink);
        final Map<String, String> bySimpleName = new LinkedHashMap<>();

        for (final JavaFile file: sink) {

            bySimpleName.put(file.typeSpec.name, file.toString());
        }
        return bySimpleName;
    }
}
