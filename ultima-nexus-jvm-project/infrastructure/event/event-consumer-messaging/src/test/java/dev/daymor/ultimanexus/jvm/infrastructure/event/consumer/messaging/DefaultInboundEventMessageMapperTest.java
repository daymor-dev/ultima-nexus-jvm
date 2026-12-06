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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DefaultInboundEventMessageMapper}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DefaultInboundEventMessageMapperTest {

    /** Serialized payload carried by the inbound messages. */
    private static final String PAYLOAD = "serialized-payload";

    /** A sample inbound message whose payload is {@link #PAYLOAD}. */
    private static final EventMessage MESSAGE
        = new EventMessage(EventType.CREATED, "OrderEntity", "", PAYLOAD, Instant.parse("2026-02-03T10:15:30Z"));

    @Test
    void shouldRebuildModelFromPayloadWhenMapping() {

        final OrderModel rebuilt = new OrderModel("ABC");
        final StubSerializer serializer = new StubSerializer(rebuilt);
        final DefaultInboundEventMessageMapper mapper = new DefaultInboundEventMessageMapper(serializer);

        final OrderModel model = mapper.toModel(MESSAGE, OrderModel.class);

        assertThat(model).as("rebuilt model").isSameAs(rebuilt);
        assertThat(serializer.lastData).as("payload deserialized").isEqualTo(PAYLOAD);
        assertThat(serializer.lastType).as("model type").isEqualTo(OrderModel.class);
    }

    @Test
    void shouldRejectNullPayloadResultWhenMapping() {

        final DefaultInboundEventMessageMapper mapper = new DefaultInboundEventMessageMapper(new StubSerializer(null));

        assertThatThrownBy(() -> mapper.toModel(MESSAGE, OrderModel.class)).as("null deserialization rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("OrderModel");
    }

    @Test
    void shouldRejectNullSerializerWhenConstructed() {

        assertThatThrownBy(() -> new DefaultInboundEventMessageMapper(null)).as("null serializer rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("serializer");
    }

    private record OrderModel(String sku) {

    }

    private static final class StubSerializer implements BaseSerializer<String> {

        /** The model {@link #deserialize} returns. */
        private final @Nullable Object result;

        /** The most recent payload passed to {@link #deserialize}. */
        private @Nullable String lastData;

        /** The most recent type passed to {@link #deserialize}. */
        private @Nullable Class<?> lastType;

        private StubSerializer(final @Nullable Object result) {

            this.result = result;
        }

        @Override
        public String serialize(final @Nullable Object object) {

            return PAYLOAD;
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T> @Nullable T deserialize(final String data, final Class<T> type) {

            lastData = data;
            lastType = type;
            return (T) result;
        }
    }
}
