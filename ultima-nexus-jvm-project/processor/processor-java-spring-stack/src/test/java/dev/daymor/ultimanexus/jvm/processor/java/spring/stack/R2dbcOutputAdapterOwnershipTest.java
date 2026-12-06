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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the row-ownership narrowing {@link R2dbcOutputAdapterGenerator} emits.
 *
 * <p>
 * Separate from the generator's other tests because these assert one capability across every
 * emitted method, and because the capability was wrong in a way no assertion covered: the scope
 * was accepted and ignored on the write path. They are written against the emitted source rather
 * than a substring of it wherever the shape matters.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcOutputAdapterOwnershipTest {

    /** The owned write port. */
    private static final String WRITE_PORT = "ReactiveOutputPortWriteByIdOwned";

    /** The save kept inside the application. */
    private static final String SAVE_INTERNAL = "SAVE_INTERNAL";

    /** The find-by-id operation. */
    private static final String FIND_BY_ID = "FIND_BY_ID";

    /** The scope-taking replacement the owned port declares. */
    private static final String OWNED_UPDATE = "Flow.Publisher<AccountEntity> updateById(final OwnershipScope scope";

    /** The emitted owner-criteria call every narrowed read shares. */
    private static final String SCOPED_CALL
        = "ownership.scoped(\"Account\", \"" + R2dbcAdapterFixtures.OWNER_PROPERTY + "\", \"\", scope)";

    /** The plain by-id query an un-owned entity keeps. */
    private static final String PLAIN_ID_QUERY = "Query.query(Criteria.where(\"id\").is(id))";

    @Test
    void shouldNarrowEveryReadOfAnOwnedEntity() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        assertThat(code).as("the resolver is constructor-injected, never looked up")
            .contains("R2dbcOwnershipResolver ownership")
            .contains("this.ownership = ownership");
        assertThat(code).as("the page narrows on the scope the caller passed in, composed synchronously")
            .contains("queryExecutor.findAllMatching(ownership.narrow(\"Account\", \""
                + R2dbcAdapterFixtures.OWNER_PROPERTY
                + "\", \"\", scope, RelationalCriteriaFactory.toCriteria(filter)), query)");
        assertThat(code).as("a total that counted unreachable rows would disagree with its own page")
            .contains("queryExecutor.countMatching(" + SCOPED_CALL + ")");
    }

    @Test
    void shouldNarrowTheByIdLookupOfAnOwnedEntity() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        // Without this a caller reads, overwrites and deletes another subject's row by guessing an
        // id, which defeats the predicate through the one path that never consults a filter.
        assertThat(code).as("findById, existsById and deleteById all combine the owner criteria")
            .contains("Criteria.where(\"id\").is(id).and(" + SCOPED_CALL + ")");
        assertThat(code).doesNotContain(PLAIN_ID_QUERY);
    }

    // This is the inverse of what the generator used to assert. Chaining the owner resolution into
    // the publisher put it at SUBSCRIPTION time, on the database client's own pipeline, where the
    // request's Reactor context is empty and no thread-local survives -- so it resolved anonymous and
    // narrowed every caller to "owner IS NULL". The scope has to arrive as a parameter instead.
    @Test
    void shouldTakeTheScopeAsParameterRatherThanResolvingItInsideThePublisher() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        assertThat(code).as("every narrowed method receives the resolved scope as an argument")
            .contains("final OwnershipScope scope");
        assertThat(code).as("nothing resolves the caller inside the chain any more")
            .doesNotContain("flatMapMany(owned ->")
            .doesNotContain("flatMap(owned ->")
            .doesNotContain("map(owner ->")
            .doesNotContain("flatMap(queryExecutor::countMatching)");
    }

    // An update gated by an existence check and then written by id lets the row change owner in between;
    // the scope has to sit in the UPDATE that writes it.
    @Test
    void shouldScopeTheUpdateInTheStatementThatWritesIt() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        assertThat(code).as("the update carries the scope in its own statement")
            .contains("conditionalWriter.updateWithin(withId, " + SCOPED_CALL + ")")
            .doesNotContain("flatMap(found -> template.update(withId))");
    }

    // A delete matching no row completes like one that removed it, so its count is what the answer rests on.
    @Test
    void shouldReportDeleteMatchingNoRowAsNotFound() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        assertThat(code).as("a delete removing nothing is not a success")
            .contains(".all().filter(deleted -> deleted > 0)"
                + ".switchIfEmpty(Mono.error(() -> new NotFoundException(AccountEntity.class, id))).then()");
    }

    @Test
    void shouldNarrowTheWritesOfAnOwnedEntityToo() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        // An unscoped write is worse than an unscoped read: a caller holding an id edits or deletes
        // a row that is not theirs.
        assertThat(code).as("the owned adapter fulfils the scope-taking write port").contains(WRITE_PORT);
        assertThat(code).as("update, delete and exists all take the scope")
            .contains("updateById(final OwnershipScope scope")
            .contains("deleteById(final OwnershipScope scope")
            .contains("existsById(final OwnershipScope scope");
    }

    @Test
    void shouldLeaveAnEntityThatDeclaresNoOwnershipUntouched() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("an un-owned entity must not gain the resolver or any narrowing")
            .doesNotContain("R2dbcOwnershipResolver")
            .doesNotContain("ownership");
        assertThat(code).as("its by-id lookup stays the plain one").contains(PLAIN_ID_QUERY);
    }

    @Test
    void shouldFulfilTheWholeOwnedWritePortWhenOnlyTheUpdateIsPersisted() {

        final String code = R2dbcAdapterFixtures.generateOwned(CrudOperationSet.of(SAVE_INTERNAL, "UPDATE_BY_ID"));

        assertThat(code).as("the owned write port carries update, delete and exists, so all three are fulfilled")
            .contains(WRITE_PORT + "<UUID, AccountEntity>")
            .contains("Flow.Publisher<Void> deleteById(final OwnershipScope scope, final UUID id)")
            .contains("Flow.Publisher<Boolean> existsById(final OwnershipScope scope, final UUID id)")
            .contains(OWNED_UPDATE);
    }

    @Test
    void shouldFulfilTheWholeOwnedWritePortWhenOnlyTheDeleteIsPersisted() {

        final String code = R2dbcAdapterFixtures.generateOwned(CrudOperationSet.of(FIND_BY_ID, "DELETE_BY_ID"));

        assertThat(code).contains(OWNED_UPDATE).contains("conditionalWriter");
    }

    @Test
    void shouldEmitNoByIdWriteForAnOwnedEntityPersistingOnlyReadsAndSave() {

        final String code
            = R2dbcAdapterFixtures.generateOwned(CrudOperationSet.of(SAVE_INTERNAL, FIND_BY_ID, "FIND_ALL"));

        assertThat(code).doesNotContain(WRITE_PORT)
            .doesNotContain("deleteById")
            .contains("ReactiveOutputPortSave<AccountEntity>");
    }
}
