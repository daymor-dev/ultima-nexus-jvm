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

package dev.daymor.ultimanexus.jvm.application.port.input.action;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortBulkAction}: the affected-row cap is a refusal, never a silent truncation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortBulkActionTest {

    /** The most rows the fixture action may write. */
    private static final int CAP = 3;

    /** Every row the fixture store holds when it is asked for more than the cap. */
    private static final int ABOVE_CAP = CAP + 1;

    /** The name every written row carries. */
    private static final String EXPIRED = "expired";

    /** The rows written back, in write order. */
    private final List<TestIdentifiable<Integer>> saved = new ArrayList<>();

    @Test
    void shouldWriteEveryMatchedRowWhenTheMatchIsWithinTheCap() {

        final BulkResult<TestIdentifiable<Integer>> result = expireAction(CAP).invoke(new Object());

        assertThat(result.affectedRows()).isEqualTo(CAP);
        assertThat(saved).hasSize(CAP).allSatisfy(row -> assertThat(row.name()).isEqualTo(EXPIRED));
    }

    @Test
    void shouldRefuseAndWriteNothingWhenTheMatchExceedsTheCap() {

        assertThatThrownBy(() -> expireAction(ABOVE_CAP).invoke(new Object()))
            .isInstanceOf(BulkSafetyViolationException.class)
            .hasMessageContaining(String.valueOf(CAP));
        assertThat(saved).isEmpty();
    }

    private InputPortBulkAction<Integer, TestIdentifiable<Integer>, Object> expireAction(final int storedRows) {

        final List<TestIdentifiable<Integer>> stored
            = IntStream.range(0, storedRows).mapToObj(id -> new TestIdentifiable<>(id, "live")).toList();
        final OutputPortFindAllFiltered<Integer, TestIdentifiable<Integer>> find
            = (filter, query) -> OffsetPage.of(stored.stream().limit(query.request().size()).toList(), query.request());
        final OutputPortSave<TestIdentifiable<Integer>> save = model -> {

            saved.add(model);
            return model;
        };

        return new InputPortBulkAction<>() {

            @Override
            public OutputPortFindAllFiltered<Integer, TestIdentifiable<Integer>> getOutputPortFindAllFiltered() {

                return find;
            }

            @Override
            public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

                return save;
            }

            @Override
            public FilterRequest filterOf(final Object command) {

                return FilterRequest.empty();
            }

            @Override
            public int maxAffectedRows() {

                return CAP;
            }

            @Override
            public TestIdentifiable<Integer> applyTo(final TestIdentifiable<Integer> entity, final Object command) {

                return new TestIdentifiable<>(entity.getId(), EXPIRED);
            }
        };
    }
}
