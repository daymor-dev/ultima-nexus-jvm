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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests {@link ReactiveServiceSaveAllOwned}: every item is claimed for the caller before the first is written,
 * so a refused claim stores nothing.
 */
class ReactiveServiceSaveAllOwnedTest {

    /** The caps every test runs under. */
    private static final BulkLimits LIMITS = BulkLimits.of(3, 100, Map.of(), BulkSafety.OFF);

    /** The name of an item the caller owns. */
    private static final String MINE = "mine";

    /** The name every refusal and every entity carries. */
    private static final String NOTE = "Note";

    /** The name of the item no one may claim. */
    private static final String FOREIGN = "foreign";

    @Test
    @DisplayName("Should store the claimed items when every item is claimable")
    void shouldStoreTheClaimedItemsWhenEveryItemIsClaimable() {

        final RecordingService service = new RecordingService();
        final BulkRequest<TestIdentifiable<Long>> request
            = BulkRequest.of(List.of(new TestIdentifiable<>(1L, MINE), new TestIdentifiable<>(2L, "also mine")));

        final BulkResult<TestIdentifiable<Long>> result
            = ReactorFlow.toMono(service.saveAll(OwnershipScope.closed(), request, LIMITS)).block();

        assertThat(result).isNotNull();
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.CREATED, BulkItemStatus.CREATED);
        assertThat(service.stored).extracting(TestIdentifiable::name)
            .containsExactly("claimed:mine", "claimed:also mine");
    }

    @Test
    @DisplayName("Should refuse the whole request and store nothing when one item cannot be claimed")
    void shouldRefuseTheWholeRequestWhenOneItemCannotBeClaimed() {

        final RecordingService service = new RecordingService();
        final BulkRequest<TestIdentifiable<Long>> request
            = BulkRequest.of(List.of(new TestIdentifiable<>(1L, MINE), new TestIdentifiable<>(2L, FOREIGN)));

        final Mono<BulkResult<TestIdentifiable<Long>>> result
            = ReactorFlow.toMono(service.saveAll(OwnershipScope.closed(), request, LIMITS));

        assertThatThrownBy(result::block).isInstanceOf(RowOwnershipViolationException.class);
        assertThat(service.stored).as("the claimable item was not written either").isEmpty();
    }

    @Test
    @DisplayName("Should refuse a request over the item cap before claiming anything")
    void shouldRefuseRequestOverTheItemCapBeforeClaimingAnything() {

        final RecordingService service = new RecordingService();
        final BulkRequest<TestIdentifiable<Long>> request = BulkRequest.of(List.of(new TestIdentifiable<>(1L, "a"),
            new TestIdentifiable<>(2L, "b"), new TestIdentifiable<>(3L, "c"), new TestIdentifiable<>(4L, FOREIGN)));

        final Mono<BulkResult<TestIdentifiable<Long>>> result
            = ReactorFlow.toMono(service.saveAll(OwnershipScope.closed(), request, LIMITS));

        assertThatThrownBy(result::block).isInstanceOf(InvalidInputException.class);
    }

    /** Claims every item except the foreign one and records what is written. */
    private static final class RecordingService implements ReactiveServiceSaveAllOwned<Long, TestIdentifiable<Long>> {

        /** The items written so far. */
        private final List<TestIdentifiable<Long>> stored = new ArrayList<>();

        @Override
        public ReactiveOutputPortSave<TestIdentifiable<Long>> getReactiveOutputPortSave() {

            return model -> ReactorFlow.toFlow(Mono.just(model));
        }

        @Override
        public Flow.Publisher<TestIdentifiable<Long>> save(final TestIdentifiable<Long> model) {

            return save(OwnershipScope.closed(), model);
        }

        @Override
        public Flow.Publisher<TestIdentifiable<Long>> save(
            final OwnershipScope scope, final TestIdentifiable<Long> model) {

            return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

                stored.add(model);
                return model;
            }));
        }

        @Override
        public Mono<TestIdentifiable<Long>> claiming(final OwnershipScope scope, final TestIdentifiable<Long> model) {

            if (FOREIGN.equals(model.name())) {

                return Mono.error(new RowOwnershipViolationException(NOTE));
            }
            return Mono.just(new TestIdentifiable<>(model.id(), "claimed:" + model.name()));
        }

        @Override
        public String getModelName() {

            return NOTE;
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }
}
