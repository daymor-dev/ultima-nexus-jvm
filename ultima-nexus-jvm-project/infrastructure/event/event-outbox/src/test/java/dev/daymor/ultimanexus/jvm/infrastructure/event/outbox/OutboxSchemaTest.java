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

package dev.daymor.ultimanexus.jvm.infrastructure.event.outbox;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutboxSchema}: the statement is idempotent and names every column the publisher writes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutboxSchemaTest {

    @Test
    void shouldCreateTheTableOnlyWhenItIsMissing() {

        assertThat(OutboxSchema.createTableSql()).startsWith("CREATE TABLE IF NOT EXISTS un_event_outbox (");
    }

    @Test
    void shouldHoldEveryColumnThePublisherWrites() {

        assertThat(OutboxSchema.createTableSql()).contains("id ", "event_type ", "entity_type ", "entity_id ",
            "payload ", "occurred_at ", "processed_at ", "attempts ");
    }
}
