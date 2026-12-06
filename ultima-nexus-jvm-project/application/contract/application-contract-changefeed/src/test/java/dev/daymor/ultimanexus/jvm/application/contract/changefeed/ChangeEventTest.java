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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link ChangeEvent} verifying the payload-carrying and
 * payload-free factories and null rejection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChangeEventTest {

    /** A sample entity type. */
    private static final String ORDER = "Order";

    /** A sample entity id. */
    private static final String ID = "42";

    @Test
    void shouldCarryPayloadWhenCreatedWithOne() {

        final Object payload = new Object();

        final ChangeEvent event = ChangeEvent.of(ORDER, ID, EventType.UPDATED, payload);

        assertThat(event.entityType()).isEqualTo(ORDER);
        assertThat(event.entityId()).isEqualTo(ID);
        assertThat(event.kind()).isEqualTo(EventType.UPDATED);
        assertThat(event.payload()).isSameAs(payload);
    }

    @Test
    void shouldCarryNoPayloadWhenCreatedPayloadFree() {

        final ChangeEvent event = ChangeEvent.of(ORDER, ID, EventType.DELETED);

        assertThat(event.payload()).isNull();
        assertThat(event.kind()).isEqualTo(EventType.DELETED);
    }

    @Test
    void shouldRejectNullEntityType() {

        assertThatNullPointerException().isThrownBy(() -> ChangeEvent.of(null, ID, EventType.CREATED))
            .withMessage("entityType");
    }

    @Test
    void shouldRejectNullEntityId() {

        assertThatNullPointerException().isThrownBy(() -> ChangeEvent.of(ORDER, null, EventType.CREATED))
            .withMessage("entityId");
    }

    @Test
    void shouldRejectNullKind() {

        assertThatNullPointerException().isThrownBy(() -> ChangeEvent.of(ORDER, ID, null)).withMessage("kind");
    }
}
