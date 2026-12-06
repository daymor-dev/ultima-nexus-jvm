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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SqlIdentifiers}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SqlIdentifiersTest {

    /** A reserved word reused across cases. */
    private static final String RESERVED = "order";

    /** An ordinary (non-reserved) identifier reused across cases. */
    private static final String ORDINARY = "reference";

    @Test
    void shouldRecognizeReservedWordWhenIdentifierCollides() {

        assertThat(SqlIdentifiers.isReserved(RESERVED)).isTrue();
        assertThat(SqlIdentifiers.isReserved("user")).isTrue();
    }

    @Test
    void shouldRecognizeReservedWordWhenCaseDiffers() {

        assertThat(SqlIdentifiers.isReserved("ORDER")).isTrue();
        assertThat(SqlIdentifiers.isReserved("Group")).isTrue();
    }

    @Test
    void shouldNotRecognizeOrdinaryIdentifierAsReserved() {

        assertThat(SqlIdentifiers.isReserved(ORDINARY)).isFalse();
        assertThat(SqlIdentifiers.isReserved("created_at")).isFalse();
    }

    @Test
    void shouldDoubleQuoteReservedIdentifierForDdl() {

        assertThat(SqlIdentifiers.quoteForDdl(RESERVED)).isEqualTo("\"order\"");
    }

    @Test
    void shouldLeaveOrdinaryIdentifierUnchangedForDdl() {

        assertThat(SqlIdentifiers.quoteForDdl(ORDINARY)).isEqualTo(ORDINARY);
    }

    @Test
    void shouldBacktickQuoteReservedIdentifierForJpa() {

        assertThat(SqlIdentifiers.quoteForJpa(RESERVED)).isEqualTo("`order`");
    }

    @Test
    void shouldLeaveOrdinaryIdentifierUnchangedForJpa() {

        assertThat(SqlIdentifiers.quoteForJpa(ORDINARY)).isEqualTo(ORDINARY);
    }
}
