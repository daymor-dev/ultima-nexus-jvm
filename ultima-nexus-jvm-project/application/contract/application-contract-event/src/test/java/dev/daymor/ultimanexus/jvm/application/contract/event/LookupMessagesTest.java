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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link LookupRequest} and {@link LookupReply}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LookupMessagesTest {

    /** The entity the messages name. */
    private static final String ENTITY = "CourierEntity";

    @Test
    void shouldCarryTheRowWhenFound() {

        final LookupReply reply = LookupReply.found(ENTITY, "{}");

        assertThat(reply.outcome()).isEqualTo(LookupReply.Outcome.FOUND);
        assertThat(reply.payload()).isEqualTo("{}");
    }

    @Test
    void shouldCarryNoRowWhenNotFound() {

        final LookupReply reply = LookupReply.notFound(ENTITY);

        assertThat(reply.outcome()).isEqualTo(LookupReply.Outcome.NOT_FOUND);
        assertThat(reply.payload()).isEmpty();
    }

    @Test
    void shouldRefuseMissingComponents() {

        assertThatThrownBy(() -> new LookupRequest(ENTITY, null, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LookupReply(null, ENTITY, "")).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldAcceptNoTenant() {

        assertThat(new LookupRequest(ENTITY, "{}", null).tenant()).isNull();
    }
}
