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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The bytes of an upload, hashed with SHA-256 while they stream to the object store.
 *
 * <p>
 * The reactive peer of the blocking hashing stream: nothing is buffered and nothing is read twice, because the digest
 * is fed by the very chunks the store consumes. {@link #checksum()} is the lower-case hexadecimal digest of what the
 * store consumed, and is known the moment the store's write has completed. Every subscription of
 * {@link #content()} starts its own digest, so a retried write hashes the bytes it sends, not those of the attempt
 * before.
 * </p>
 *
 * {@snippet :
 *
 * HashedContent hashed = HashedContent.of(content);
 *
 * Mono<String> checksum
 *     = ReactorFlow.toFlux(port.store(request(hashed.content()))).then(Mono.fromSupplier(hashed::checksum));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HashedContent {

    /** The hash the framework identifies content by. */
    private static final String ALGORITHM = "SHA-256";

    /** The bytes being stored. */
    private final Flow.Publisher<ByteBuffer> source;

    /** The digest of the latest subscription. */
    private final AtomicReference<MessageDigest> digest = new AtomicReference<>();

    /** The checksum of the latest subscription once asked for. */
    private final AtomicReference<String> result = new AtomicReference<>();

    private HashedContent(final Flow.Publisher<ByteBuffer> source) {

        this.source = source;
    }

    /**
     * Wraps the bytes of an upload.
     *
     * @param  content the bytes, as the store reads them.
     * @return         the hashed content.
     */
    public static HashedContent of(final Flow.Publisher<ByteBuffer> content) {

        return new HashedContent(Objects.requireNonNull(content, "content"));
    }

    /**
     * Returns the bytes, each chunk feeding the digest as it passes.
     *
     * @return the bytes to hand to the store.
     */
    public Flow.Publisher<ByteBuffer> content() {

        return ReactorFlow.toFlow(Flux.defer(() -> {

            final MessageDigest fresh = sha256();
            digest.set(fresh);
            result.set(null);
            return ReactorFlow.toFlux(source).doOnNext(chunk -> fresh.update(chunk.duplicate()));
        }));
    }

    /**
     * Returns the checksum of the bytes the store consumed.
     *
     * @return                       the lower-case hexadecimal SHA-256.
     * @throws IllegalStateException when the content was never consumed.
     */
    public String checksum() {

        final MessageDigest consumed = digest.get();

        if (consumed == null) {

            throw new IllegalStateException("The content was not consumed, so it has no checksum");
        }
        result.compareAndSet(null, HexFormat.of().formatHex(consumed.digest()));
        return result.get();
    }

    private static MessageDigest sha256() {

        try {

            return MessageDigest.getInstance(ALGORITHM);
        } catch (final NoSuchAlgorithmException impossible) {

            throw new IllegalStateException(ALGORITHM + " is required by every Java runtime", impossible);
        }
    }
}
