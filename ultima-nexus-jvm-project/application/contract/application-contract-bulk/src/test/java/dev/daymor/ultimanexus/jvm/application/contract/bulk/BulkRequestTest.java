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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkRequest} factory methods, defensive
 * copying, and the {@code clientIds}/{@code items} size
 * invariant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkRequestTest {

    /** Sample first item. */
    private static final String ITEM_A = "a";

    /** Sample second item. */
    private static final String ITEM_B = "b";

    /** Sample client identifier for the first item. */
    private static final String CLIENT_A = "ref-a";

    /** Sample client identifier for the second item. */
    private static final String CLIENT_B = "ref-b";

    @Test
    void shouldBuildMinimalRequestFromItemsOnly() {

        final BulkRequest<String> request = BulkRequest.of(List.of(ITEM_A, ITEM_B));

        assertThat(request.items()).containsExactly(ITEM_A, ITEM_B);
        assertThat(request.clientIds()).isNull();
        assertThat(request.strategyOverride()).isNull();
        assertThat(request.strictHandling()).isNull();
        assertThat(request.isEmpty()).isFalse();
    }

    @Test
    void shouldBuildFullySpecifiedRequestViaCanonicalConstructor() {

        final BulkRequest<String> request = new BulkRequest<>(List.of(ITEM_A, ITEM_B), List.of(CLIENT_A, CLIENT_B),
            BulkStrategy.ALL_OR_NOTHING, true);

        assertThat(request.clientIds()).containsExactly(CLIENT_A, CLIENT_B);
        assertThat(request.strategyOverride()).isEqualTo(BulkStrategy.ALL_OR_NOTHING);
        assertThat(request.strictHandling()).isTrue();
        assertThat(request.clientIdAt(0)).isEqualTo(CLIENT_A);
        assertThat(request.clientIdAt(1)).isEqualTo(CLIENT_B);
    }

    @Test
    void shouldBuildRequestWithStrategyOverrideViaFactory() {

        final BulkRequest<String> request = BulkRequest.of(List.of(ITEM_A), BulkStrategy.BEST_EFFORT);

        assertThat(request.strategyOverride()).isEqualTo(BulkStrategy.BEST_EFFORT);
        assertThat(request.clientIds()).isNull();
        assertThat(request.strictHandling()).isNull();
    }

    @Test
    void shouldReturnNullClientIdWhenNoClientIdsSupplied() {

        final BulkRequest<String> request = BulkRequest.of(List.of(ITEM_A));

        assertThat(request.clientIdAt(0)).isNull();
    }

    @Test
    void shouldThrowWhenClientIdIndexOutOfRange() {

        final BulkRequest<String> request = BulkRequest.of(List.of(ITEM_A));

        assertThatExceptionOfType(IndexOutOfBoundsException.class).isThrownBy(() -> request.clientIdAt(1));
    }

    @Test
    void shouldDefensivelyCopyItems() {

        final List<String> mutable = new ArrayList<>(List.of(ITEM_A));

        final BulkRequest<String> request = BulkRequest.of(mutable);
        mutable.add(ITEM_B);

        assertThat(request.items()).containsExactly(ITEM_A);
    }

    @Test
    void shouldRejectNullItems() {

        assertThatNullPointerException().isThrownBy(() -> BulkRequest.of(null)).withMessageContaining("items");
    }

    @Test
    void shouldRejectClientIdsOfDifferentSizeThanItems() {

        assertThatThrownBy(() -> new BulkRequest<>(List.of(ITEM_A, ITEM_B), List.of(CLIENT_A), null, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("same size");
    }

    @Test
    void shouldReportEmptyForNoItems() {

        assertThat(BulkRequest.of(List.<String>of()).isEmpty()).isTrue();
    }
}
