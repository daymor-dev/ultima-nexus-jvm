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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkRequestParser}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkRequestParserTest {

    /** An unrecognised bulk-strategy name. */
    private static final String BAD_STRATEGY = "atomic";

    /** Parser under test — stateless. */
    private final BulkRequestParser parser = new BulkRequestParser();

    @Test
    void shouldNormaliseEnvelopeFieldsWhenStrategyOmitted() {

        final BulkRequest<String> request = parser.toBulkRequest(List.of("a", "b"), null, null, null);

        assertThat(request.items()).containsExactly("a", "b");
        assertThat(request.strategyOverride()).isNull();
        assertThat(request.strictHandling()).isNull();
    }

    @Test
    void shouldParseHyphenatedStrategyNameCaseInsensitively() {

        final BulkRequest<String> request = parser.toBulkRequest(List.of("a"), null, "all-or-nothing", Boolean.TRUE);

        assertThat(request.strategyOverride()).isEqualTo(BulkStrategy.ALL_OR_NOTHING);
        assertThat(request.strictHandling()).isEqualTo(Boolean.TRUE);
    }

    @Test
    void shouldRejectUnknownStrategyName() {

        assertThatThrownBy(() -> parser.toBulkRequest(List.of("a"), null, BAD_STRATEGY, null))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(BAD_STRATEGY);
    }

    @Test
    void shouldRejectMismatchedClientIdsSize() {

        assertThatThrownBy(() -> parser.toBulkRequest(List.of("a", "b"), List.of("only-one"), null, null))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("clientIds");
    }

    @Test
    void shouldAcceptEmptyClientIdsWhenItemsListIsAlsoEmpty() {

        final BulkRequest<String> request = parser.toBulkRequest(List.of(), List.of(), null, null);

        assertThat(request.items()).isEmpty();
        assertThat(request.clientIds()).isNotNull().isEmpty();
    }

    @Test
    void shouldReturnNullStrategyWhenStrategyArgIsBlank() {

        final BulkRequest<String> request = parser.toBulkRequest(List.of("a"), null, "   ", null);

        assertThat(request.strategyOverride()).isNull();
    }

    @Test
    void shouldPropagateFalseStrictHandlingFlag() {

        final BulkRequest<String> request = parser.toBulkRequest(List.of("a"), null, null, Boolean.FALSE);

        assertThat(request.strictHandling()).isEqualTo(Boolean.FALSE);
    }
}
