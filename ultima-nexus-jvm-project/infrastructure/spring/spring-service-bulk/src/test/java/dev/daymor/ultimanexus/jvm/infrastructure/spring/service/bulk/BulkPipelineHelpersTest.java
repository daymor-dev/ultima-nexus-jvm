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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class BulkPipelineHelpersTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 3;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldAcceptRequestWithinItemCap() {

        assertThatCode(() -> BulkRequestPreconditions.requireWithinItemCap(MAX_ITEMS, LIMITS))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectRequestExceedingItemCap() {

        assertThatExceptionOfType(InvalidInputException.class)
            .isThrownBy(() -> BulkRequestPreconditions.requireWithinItemCap(MAX_ITEMS + 1, LIMITS))
            .withMessageContaining("exceeds the configured maximum");
    }

    @Test
    void shouldResolveDefaultStrategyWhenRequestCarriesNoOverride() {

        final BulkRequest<String> request = BulkRequest.of(List.of("a"));

        assertThat(BulkStrategyResolver.resolve(request, BulkStrategy.PARTIAL)).isEqualTo(BulkStrategy.PARTIAL);
    }

    @Test
    void shouldResolveOverrideWhenRequestCarriesOne() {

        final BulkRequest<String> request = BulkRequest.of(List.of("a"), BulkStrategy.ALL_OR_NOTHING);

        assertThat(BulkStrategyResolver.resolve(request, BulkStrategy.PARTIAL)).isEqualTo(BulkStrategy.ALL_OR_NOTHING);
    }
}
