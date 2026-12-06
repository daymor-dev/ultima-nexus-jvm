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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link HashedContent}: the checksum is the SHA-256 of exactly the bytes the store consumed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HashedContentTest {

    /** The SHA-256 of the text "abc". */
    private static final String ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void shouldHashTheChunksTheStoreConsumesWithoutChangingThem() {

        final HashedContent hashed = HashedContent.of(chunks("a", "b", "c"));

        final String stored = ReactorFlow.toFlux(hashed.content())
            .map(chunk -> StandardCharsets.UTF_8.decode(chunk).toString())
            .collectList()
            .map(parts -> String.join("", parts))
            .block();

        assertThat(stored).isEqualTo("abc");
        assertThat(hashed.checksum()).isEqualTo(ABC).isEqualTo(hashed.checksum());
    }

    @Test
    void shouldHashWhatEachSubscriptionSendsNotTheAttemptBefore() {

        final HashedContent hashed = HashedContent.of(chunks("abc"));

        ReactorFlow.toFlux(hashed.content()).blockLast();
        ReactorFlow.toFlux(hashed.content()).blockLast();

        assertThat(hashed.checksum()).isEqualTo(ABC);
    }

    @Test
    void shouldHaveNoChecksumBeforeTheContentIsConsumed() {

        final HashedContent hashed = HashedContent.of(chunks("abc"));

        assertThatThrownBy(hashed::checksum).isInstanceOf(IllegalStateException.class);
    }

    private static Flow.Publisher<ByteBuffer> chunks(final String... parts) {

        return ReactorFlow.toFlow(Flux.just(parts).map(part -> ByteBuffer.wrap(part.getBytes(StandardCharsets.UTF_8))));
    }
}
