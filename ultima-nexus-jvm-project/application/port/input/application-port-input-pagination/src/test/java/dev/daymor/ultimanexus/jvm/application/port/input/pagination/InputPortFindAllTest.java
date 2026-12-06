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

package dev.daymor.ultimanexus.jvm.application.port.input.pagination;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the default methods of {@link InputPortFindAll}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortFindAllTest {

    /** Page size used throughout these tests. */
    private static final int PAGE_SIZE = 10;

    /** Sample fetch-plan path asserted on the captured query. */
    private static final String COMPANY_PATH = "company";

    @Test
    void shouldDelegateToOutputPortWhenFindAllCalledWithFullQuery() {

        final FindAllQuery<TestModel> query
            = new FindAllQuery<>(PageRequest.ofSize(PAGE_SIZE), Order.by(Sort.asc("name")), FetchPlan.of(COMPANY_PATH));
        final TestModel model = new TestModel(UUID.randomUUID());
        final Page<TestModel> expected = OffsetPage.of(List.of(model), query.request());
        final AtomicReference<FindAllQuery<TestModel>> captured = new AtomicReference<>();
        final InputPortFindAll<UUID, TestModel> port = capturingPort(received -> {

            captured.set(received);
            return expected;
        });

        final Page<TestModel> actual = port.findAll(query);

        assertThat(actual).isSameAs(expected);
        assertThat(captured.get()).isSameAs(query);
        assertThat(captured.get().fetchPlan().paths()).containsExactly(COMPANY_PATH);
    }

    @Test
    void shouldRequestFirstPageOfDefaultCapWhenFindAllCalledWithNoArgs() {

        final TestModel model = new TestModel(UUID.randomUUID());
        final AtomicReference<FindAllQuery<TestModel>> captured = new AtomicReference<>();
        final InputPortFindAll<UUID, TestModel> port = capturingPort(received -> {

            captured.set(received);
            return OffsetPage.of(List.of(model), received.request());
        });

        final List<TestModel> actual = port.findAll();

        assertThat(actual).containsExactly(model);
        final FindAllQuery<TestModel> received = captured.get();
        assertThat(received.request().page()).isEqualTo(PageRequest.FIRST_PAGE);
        assertThat(received.request().size()).isEqualTo(ListReadable.DEFAULT_PAGE_CAP);
        assertThat(received.request().requestTotal()).isFalse();
        assertThat(received.order().isUnsorted()).isTrue();
        assertThat(received.fetchPlan().isEmpty()).isTrue();
    }

    private static InputPortFindAll<UUID, TestModel> capturingPort(final OutputPortFindAll<UUID, TestModel> output) {

        return () -> output;
    }

    /**
     * Minimal identifiable test model.
     *
     * @param id The UUID identifier.
     */
    private record TestModel(UUID id) implements Identifiable<UUID> {

        /** Serialization version identifier. */
        @java.io.Serial
        private static final long serialVersionUID = 1L;

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }

        @Override
        public boolean equals(final @Nullable Object other) {

            return other instanceof TestModel otherModel && id.equals(otherModel.id);
        }

        @Override
        public int hashCode() {

            return id.hashCode();
        }
    }
}
