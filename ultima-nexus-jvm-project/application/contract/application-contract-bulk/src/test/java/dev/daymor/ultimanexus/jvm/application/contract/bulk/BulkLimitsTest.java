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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkLimits} validation, defensive copying
 * of the per-operation policy map, the per-operation lookup with
 * its {@link BulkSafety#OFF} default, the
 * {@link FilteredWriteBounds} shortcuts, and the
 * {@link BulkLimits#of} convenience factory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkLimitsTest {

    /** Sample maximum items per body-driven request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per filtered write. */
    private static final int MAX_AFFECTED = 10_000;

    /** Sample bounded-write row cap. */
    private static final int ROW_BOUND = 50;

    /** Sample bounded-write ordering attribute. */
    private static final String ORDER_BY = "createdAt";

    @Test
    void shouldExposeConfiguredCapsAndPolicies() {

        final BulkLimits limits = new BulkLimits(MAX_ITEMS, MAX_AFFECTED,
            Map.of(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE, BulkOperation.UPDATE_ALL, BulkSafety.WARN),
            BulkSafety.OFF, FilteredWriteBounds.dryRunOnly());

        assertThat(limits.maxItems()).isEqualTo(MAX_ITEMS);
        assertThat(limits.maxAffectedRows()).isEqualTo(MAX_AFFECTED);
        assertThat(limits.idempotencyRequiredPolicy()).isEqualTo(BulkSafety.OFF);
        assertThat(limits.dryRun()).isTrue();
        assertThat(limits.filterRequiredPolicyFor(BulkOperation.DELETE_ALL)).isEqualTo(BulkSafety.ENFORCE);
        assertThat(limits.filterRequiredPolicyFor(BulkOperation.UPDATE_ALL)).isEqualTo(BulkSafety.WARN);
    }

    @Test
    void shouldExposeFilteredWriteBoundShortcuts() {

        final BulkLimits limits = new BulkLimits(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF,
            new FilteredWriteBounds(false, ROW_BOUND, ORDER_BY, true));

        assertThat(limits.dryRun()).isFalse();
        assertThat(limits.limit()).isEqualTo(ROW_BOUND);
        assertThat(limits.orderBy()).isEqualTo(ORDER_BY);
        assertThat(limits.missingAsDefault()).isTrue();
    }

    @Test
    void shouldDefaultBoundsToNoneInTheConvenienceFactory() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

        assertThat(limits.dryRun()).isFalse();
        assertThat(limits.limit()).isNull();
        assertThat(limits.orderBy()).isNull();
        assertThat(limits.missingAsDefault()).isFalse();
        assertThat(limits.maxItems()).isEqualTo(MAX_ITEMS);
        assertThat(limits.maxAffectedRows()).isEqualTo(MAX_AFFECTED);
    }

    @Test
    void shouldDefaultToOffForOperationsNotInTheMap() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

        assertThat(limits.filterRequiredPolicyFor(BulkOperation.SAVE_ALL)).isEqualTo(BulkSafety.OFF);
        assertThat(limits.filterRequiredPolicyFor(BulkOperation.DELETE_FILTERED)).isEqualTo(BulkSafety.OFF);
    }

    @Test
    void shouldDefensivelyCopyThePolicyMap() {

        final Map<BulkOperation, BulkSafety> mutable = new EnumMap<>(BulkOperation.class);
        mutable.put(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE);

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, mutable, BulkSafety.OFF);
        mutable.put(BulkOperation.UPDATE_ALL, BulkSafety.WARN);

        assertThat(limits.filterRequiredPolicyByOp()).containsOnlyKeys(BulkOperation.DELETE_ALL);
    }

    @Test
    void shouldRejectNonPositiveMaxItems() {

        assertThatThrownBy(() -> BulkLimits.of(0, MAX_AFFECTED, Map.of(), BulkSafety.OFF))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxItems");
    }

    @Test
    void shouldRejectNonPositiveMaxAffectedRows() {

        assertThatThrownBy(() -> BulkLimits.of(MAX_ITEMS, -1, Map.of(), BulkSafety.OFF))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxAffectedRows");
    }

    @Test
    void shouldRejectNullPolicyMap() {

        assertThatNullPointerException().isThrownBy(() -> BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, null, BulkSafety.OFF))
            .withMessageContaining("filterRequiredPolicyByOp");
    }

    @Test
    void shouldRejectNullIdempotencyPolicy() {

        assertThatNullPointerException().isThrownBy(() -> BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), null))
            .withMessageContaining("idempotencyRequiredPolicy");
    }

    @Test
    void shouldRejectNullFilteredWriteBounds() {

        assertThatNullPointerException()
            .isThrownBy(() -> new BulkLimits(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF, null))
            .withMessageContaining("filteredWriteBounds");
    }
}
