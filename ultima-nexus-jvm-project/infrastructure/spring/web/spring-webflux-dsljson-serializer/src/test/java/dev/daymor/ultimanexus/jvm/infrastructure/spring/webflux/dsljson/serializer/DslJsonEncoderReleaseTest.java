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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer;

import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.PooledByteBufAllocator;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.buffer.NettyDataBuffer;
import org.springframework.core.io.buffer.NettyDataBufferFactory;
import org.springframework.http.MediaType;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer.DslJsonCodecTest.Point;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DslJsonEncoder}'s buffer ownership when a published
 * collection fails partway.
 *
 * <p>
 * The elements of a multi-element publisher are encoded one by one and held
 * until the source completes, so they can be joined into one array. A source
 * that errors after some elements leaves those buffers unjoined: on a pooled
 * allocator, each one not released is memory the server never gets back. The
 * test counts references on Netty's pooled buffers, because a heap buffer's
 * release is a no-op and could not tell a leak from a release.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonEncoderReleaseTest {

    /** The failure the source ends with, after its first elements. */
    private static final String FAILURE = "gone";

    /** The encoder under test. */
    private final DslJsonEncoder encoder = new DslJsonEncoder(new DslJsonSerializer());

    @Test
    void shouldReleaseTheEncodedElementsWhenTheSourceFailsMidway() {

        final RecordingFactory factory = new RecordingFactory();
        final Flux<Point> failing
            = Flux.concat(Flux.just(new Point(1, 2), new Point(3, 4)), Flux.error(new IllegalStateException(FAILURE)));

        assertThatThrownBy(() -> encoder
            .encode(failing, factory, ResolvableType.forClass(Point.class), MediaType.APPLICATION_JSON, null)
            .blockLast()).hasMessage(FAILURE);

        assertThat(factory.allocated).as("both elements were encoded before the source failed").hasSize(2);
        assertThat(factory.allocated).extracting(buffer -> buffer.getNativeBuffer().refCnt())
            .as("every encoded element is released rather than left to the pool")
            .containsOnly(0);
    }

    /** A pooled Netty factory remembering every buffer it wraps, so each can be checked for release. */
    private static final class RecordingFactory extends NettyDataBufferFactory {

        /** The buffers wrapped so far. */
        private final List<NettyDataBuffer> allocated = new ArrayList<>();

        private RecordingFactory() {

            super(PooledByteBufAllocator.DEFAULT);
        }

        @Override
        public NettyDataBuffer wrap(final byte[] bytes) {

            final NettyDataBuffer buffer = allocateBuffer(bytes.length).write(bytes);
            allocated.add(buffer);
            return buffer;
        }
    }
}
