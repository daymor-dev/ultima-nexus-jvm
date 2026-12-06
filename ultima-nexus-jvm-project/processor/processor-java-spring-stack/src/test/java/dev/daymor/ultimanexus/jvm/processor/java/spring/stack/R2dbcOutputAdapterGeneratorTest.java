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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link R2dbcOutputAdapterGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcOutputAdapterGeneratorTest {

    /** The generated save signature, sliced from to assert on one method body. */
    private static final String SAVE_SIGNATURE = "save(final AccountEntity model)";

    /** The Flow-publisher return-type token shared across reactive assertions. */
    private static final String FLOW_PUBLISHER = "Flow.Publisher";

    /** The generated loader signature for the fixture's single reference. */
    private static final String OWNER_LOADER = "loadOwner(final List<AccountEntity> rows)";

    /** The Spring stereotype the generated adapter carries. */
    private static final String REPOSITORY = "@Repository";

    @Test
    void shouldImplementReactivePortsOverTemplateWhenGenerating() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("class").contains("class AccountPersistenceAdapter");
        assertThat(code).as("stereotype").contains(REPOSITORY);
        assertThat(code).as("template field").contains("R2dbcEntityTemplate template");
        assertThat(code).as("executor field").contains("R2dbcQueryExecutor<AccountEntity>");
        assertThat(code).as("reactive save port").contains("ReactiveOutputPortSave<AccountEntity>");
        assertThat(code).as("reactive find-by-id port").contains("ReactiveOutputPortFindById<UUID, AccountEntity>");
        assertThat(code).as("reactive delete-by-id port").contains("ReactiveOutputPortDeleteById<UUID>");
    }

    @Test
    void shouldReturnFlowPublisherFromEveryMethodWhenGenerating() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("save returns Flow.Publisher").contains(FLOW_PUBLISHER + "<AccountEntity> save");
        assertThat(code).as("findById returns Flow.Publisher").contains(FLOW_PUBLISHER + "<AccountEntity> findById");
        assertThat(code).as("existsById returns Flow.Publisher").contains(FLOW_PUBLISHER + "<Boolean> existsById");
        assertThat(code).as("deleteById returns Flow.Publisher").contains(FLOW_PUBLISHER + "<Void> deleteById");
        assertThat(code).as("bridges through ReactorFlow").contains("ReactorFlow.toFlow");
    }

    @Test
    void shouldWriteTheForeignKeyInTheSameStatementAsTheRow() {

        final String code = R2dbcAdapterFixtures.generateWithReference();
        final String save = bodyOf(code, SAVE_SIGNATURE);

        // The key is a mapped column of the row, so the insert writes it; a follow-up UPDATE would be a
        // second statement that a failure can separate from the first.
        assertThat(save).as("the row is inserted with its key").contains("template.insert(withId))");
        assertThat(code).as("no statement sets the key on its own")
            .doesNotContain("rowsUpdated()")
            .doesNotContain("UPDATE ");
        assertThat(code).as("a single-statement write needs no transaction boundary")
            .doesNotContain("TransactionalOperator")
            .doesNotContain("ReactiveTransactionManager");
    }

    @Test
    void shouldLoadEachReferenceOnceForWholePage() {

        final String code = R2dbcAdapterFixtures.generateWithReference();
        final String findAll = bodyOf(code, "findAll(final FilterRequest filter");
        final String loader = bodyOf(code, OWNER_LOADER);

        assertThat(findAll).as("the page is collected, so its references load together")
            .contains(".collectList()")
            .contains(".flatMap(this::withReferences)");
        assertThat(loader).as("one query per reference, over every key the page holds")
            .contains("rows.stream().map(AccountEntity::ownerId)")
            .contains("Criteria.where(\"id\").in(keys)")
            .contains("collectMap(OwnerEntity::getId)");
        assertThat(code).as("no per-row lookup of the foreign key remains")
            .doesNotContain("getDatabaseClient()")
            .doesNotContain("SELECT ");
    }

    @Test
    void shouldSkipTheReferenceQueryWhenNoRowHoldsKey() {

        final String loader = bodyOf(R2dbcAdapterFixtures.generateWithReference(), OWNER_LOADER);

        // An empty IN () is a syntax error on PostgreSQL, and a page of rows with no reference set is
        // ordinary rather than exceptional.
        assertThat(loader).as("an empty key set answers without a query")
            .contains("if (keys.isEmpty())")
            .contains("Mono.just(Collections.emptyMap())");
    }

    @Test
    void shouldAttachEveryReferenceInOneRebuildWhenRowHoldsSeveral() {

        final String withReferences = bodyOf(R2dbcAdapterFixtures.generateWithTwoReferences(),
            "withReferences(final List<AccountEntity> rows)");

        // Rebuilding once per reference would lose the keys of the references not attached yet, since a
        // rebuilt row derives each key from its reference.
        assertThat(withReferences).as("both maps are loaded before any row is rebuilt")
            .contains("loadOwner(rows).flatMap(ownerById -> loadCoverArt(rows).map(coverArtById ->")
            .contains(".owner(ownerById.get(row.ownerId())).coverArt(coverArtById.get(row.coverArtId())).build()");
        assertThat(withReferences).as("each row is rebuilt exactly once").containsOnlyOnce(".build()");
    }

    @Test
    void shouldReadSingleRowsReferencesThroughTheSameBatchLoader() {

        final String findById = bodyOf(R2dbcAdapterFixtures.generateWithReference(), "findById(final UUID id)");

        assertThat(findById).as("a lookup reuses the page loader rather than a per-row query")
            .contains(".flatMap(row -> withReferences(List.of(row)))")
            .contains(".map(List::getFirst)");
    }

    @Test
    void shouldInsertUnconditionallyOnSaveWhenGenerating() {

        final String save = bodyOf(R2dbcAdapterFixtures.generate(), SAVE_SIGNATURE);

        assertThat(save).as("id assigned on save").contains("UUID.randomUUID()");
        assertThat(save).as("a create inserts").contains("template.insert(withId)");
        // Asserted on the save body alone: template.exists( is also emitted by existsById and
        // template.update( by updateById, so a whole-file contains() cannot see an upsert at all.
        assertThat(save).as("a create must not read-then-branch: that silently overwrites the row a supplied id names")
            .doesNotContain("template.exists(")
            .doesNotContain("template.update(");
    }

    // Slices the generated source from a method signature to the blank line that ends its body, so an
    // assertion is about one method rather than the whole file.
    private static String bodyOf(final String code, final String signature) {

        final int start = code.indexOf(signature);

        assertThat(start).as("the generated source declares " + signature).isNotNegative();

        final int end = code.indexOf("\n\n", start);

        if (end < 0) {

            return code.substring(start);
        }

        return code.substring(start, end);
    }

    @Test
    void shouldDelegateFilteredFindAndCountToExecutorWhenGenerating() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("filtered find delegates").contains("queryExecutor.findAll(filter, query)");
        assertThat(code).as("count delegates").contains("queryExecutor.count(filter)");
        assertThat(code).as("reactive count-filtered port").contains("ReactiveOutputPortCountFiltered<UUID>");
    }
}
