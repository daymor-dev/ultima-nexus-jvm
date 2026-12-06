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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InMemoryInboundMessageLedger}, verifying that a
 * repeat is recognised and that the retained window stays bounded.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InMemoryInboundMessageLedgerTest {

    /** The first message identifier the fixtures record. */
    private static final String FIRST = "msg-1";

    /** The second message identifier the fixtures record. */
    private static final String SECOND = "msg-2";

    @Test
    void shouldReportTheFirstSightingOfAnIdentifier() {

        final InboundMessageLedger ledger = new InMemoryInboundMessageLedger();

        assertThat(ledger.firstSighting(FIRST)).isTrue();
    }

    @Test
    void shouldRecogniseRepeatOfTheSameIdentifier() {

        final InboundMessageLedger ledger = new InMemoryInboundMessageLedger();
        ledger.firstSighting(FIRST);

        assertThat(ledger.firstSighting(FIRST)).isFalse();
    }

    @Test
    void shouldTreatDistinctIdentifiersSeparately() {

        final InboundMessageLedger ledger = new InMemoryInboundMessageLedger();
        ledger.firstSighting(FIRST);

        assertThat(ledger.firstSighting(SECOND)).isTrue();
    }

    @Test
    void shouldForgetTheOldestIdentifierOnceTheWindowIsFull() {

        final InboundMessageLedger ledger = new InMemoryInboundMessageLedger(1);
        ledger.firstSighting(FIRST);
        ledger.firstSighting(SECOND);

        assertThat(ledger.firstSighting(FIRST)).as("the window retains only the most recent identifier").isTrue();
    }

    @Test
    void shouldRejectNonPositiveWindow() {

        assertThatThrownBy(() -> new InMemoryInboundMessageLedger(0)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at least one identifier");
    }
}
