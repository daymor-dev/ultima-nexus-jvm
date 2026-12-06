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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient.ResponseSpec;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code BEST_EFFORT} on the reactive stack means what the blocking stack means by it: the items run in one
 * outer transaction with a savepoint each, so a row the store refuses is rolled back to its savepoint while the
 * rows around it commit together.
 *
 * <p>
 * The store is PostgreSQL, which aborts a whole transaction after a refused statement unless the statement ran in
 * a savepoint; the survivor after the refused item being stored is therefore only possible because that item was
 * rolled back to its own savepoint. That the items share one outer transaction is asserted where the transaction
 * manager is observable, in the unit test of the series.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VoucherBulkBestEffortFT extends AbstractVoucherBulkFt {

    /** The request key naming the transaction strategy. */
    private static final String STRATEGY = "strategyOverride";

    /** The strategy that isolates each item in a savepoint. */
    private static final String BEST_EFFORT = "BEST_EFFORT";

    /** The statement counting the rows stored under a code. */
    private static final String COUNT = "SELECT count(*) AS total FROM voucher WHERE code = :code";

    /** The JSON path of the third outcome's status. */
    private static final String THIRD_STATUS = "$.outcomes[2].status";

    /** The status of a created item. */
    private static final String CREATED = "CREATED";

    /** The reactive client used to read the writing transaction. */
    @Autowired
    private DatabaseClient database;

    @Test
    void shouldRollBackOnlyTheRefusedItemAndCommitTheSurvivors() {

        final String first = unique("best-first");
        final String refused = unique("best-refused");
        final String last = unique("best-last");

        send(BEST_EFFORT, first, refused, last).expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(FIRST_STATUS)
            .isEqualTo(CREATED)
            .jsonPath(SECOND_STATUS)
            .isEqualTo(FAILED)
            .jsonPath(THIRD_STATUS)
            .isEqualTo(CREATED);

        assertThat(countOf(first)).as("the first survivor was committed").isEqualTo(1);
        assertThat(countOf(refused)).as("the refused item left no row behind").isZero();
        assertThat(countOf(last)).as("the survivor after the refused item was committed too").isEqualTo(1);
    }

    private ResponseSpec send(final String strategy, final String first, final String refused, final String last) {

        return client().post()
            .uri(BULK)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(ITEMS,
                List.of(Map.of(CODE, first, BALANCE, POSITIVE_BALANCE),
                    Map.of(CODE, refused, BALANCE, NEGATIVE_BALANCE), Map.of(CODE, last, BALANCE, POSITIVE_BALANCE)),
                STRATEGY, strategy))
            .exchange();
    }

    private Long countOf(final String code) {

        return database.sql(COUNT).bind(CODE, code).map(row -> row.get("total", Long.class)).one().block();
    }
}
