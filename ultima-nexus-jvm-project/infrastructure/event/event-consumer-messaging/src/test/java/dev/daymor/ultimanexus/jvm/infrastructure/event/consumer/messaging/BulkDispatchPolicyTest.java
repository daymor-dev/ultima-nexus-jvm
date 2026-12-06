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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkDispatchPolicy}, the delivery rules the blocking and the reactive bulk dispatchers share.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkDispatchPolicyTest {

    /** The resolved per-entity bulk limits. */
    private static final BulkLimits LIMITS = BulkLimits.of(100, 10_000, Map.of(), BulkSafety.OFF);

    /** The operation label used in diagnostics. */
    private static final String OPERATION = "saveAll";

    @Test
    void shouldRunAtomicBatchAllOrNothing() {

        assertThat(new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC).strategy())
            .isEqualTo(BulkStrategy.ALL_OR_NOTHING);
    }

    @Test
    void shouldRunBestEffortBatchPartially() {

        assertThat(new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.BEST_EFFORT).strategy())
            .isEqualTo(BulkStrategy.PARTIAL);
    }

    @Test
    void shouldRefuseAtomicBatchWithFailedItem() {

        final BulkDispatchPolicy policy = new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC);
        final BulkResult<String> failed = new BulkResult<>(List.of(), 1, 2, 1, null);

        assertThatThrownBy(() -> policy.enforce(OPERATION, failed)).isInstanceOf(BulkMessageException.class)
            .hasMessageContaining(OPERATION)
            .hasMessageContaining("2 item(s)");
    }

    @Test
    void shouldAcceptAtomicBatchWithoutFailedItems() {

        final BulkDispatchPolicy policy = new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.ATOMIC);
        final BulkResult<String> clean = new BulkResult<>(List.of(), 1, 0, 1, null);

        assertThatCode(() -> policy.enforce(OPERATION, clean)).doesNotThrowAnyException();
    }

    @Test
    void shouldAcceptBestEffortBatchWithFailedItems() {

        final BulkDispatchPolicy policy = new BulkDispatchPolicy(LIMITS, BulkDeliverySemantic.BEST_EFFORT);
        final BulkResult<String> failed = new BulkResult<>(List.of(), 1, 2, 1, null);

        assertThatCode(() -> policy.enforce(OPERATION, failed)).doesNotThrowAnyException();
    }
}
