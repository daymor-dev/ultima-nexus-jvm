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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FilteredWriteCap}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilteredWriteCapTest {

    /** The affected-row cap of the limits under test. */
    private static final int CAP = 3;

    /** The limits under test. */
    private static final BulkLimits LIMITS = BulkLimits.of(CAP, CAP, Map.of(), BulkSafety.OFF);

    @Test
    @DisplayName("Should return the result unchanged when the write affected no more rows than the cap")
    void shouldReturnTheResultWithinTheCap() {

        final BulkResult<String> result = BulkResult.filtered(CAP);

        assertThat(FilteredWriteCap.enforce(result, LIMITS)).isSameAs(result);
    }

    @Test
    @DisplayName("Should refuse the write when it affected more rows than the cap allows")
    void shouldRefuseTheResultOverTheCap() {

        assertThatThrownBy(() -> FilteredWriteCap.enforce(BulkResult.filtered(CAP + 1), LIMITS))
            .isInstanceOf(BulkSafetyViolationException.class)
            .hasMessageContaining(String.valueOf(CAP));
    }
}
