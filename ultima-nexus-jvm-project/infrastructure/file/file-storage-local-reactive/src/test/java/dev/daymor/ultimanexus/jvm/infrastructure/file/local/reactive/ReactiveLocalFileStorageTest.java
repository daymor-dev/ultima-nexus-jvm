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

package dev.daymor.ultimanexus.jvm.infrastructure.file.local.reactive;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.Flow;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ReactiveLocalFileStorage}, exercising the non-blocking
 * store / retrieve / delete round-trip against a real temporary directory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveLocalFileStorageTest {

    /** Sample bucket name. */
    private static final String BUCKET = "manifests";

    /** Sample object key. */
    private static final String KEY = "2026/manifest-1.txt";

    /** Sample content type. */
    private static final String CONTENT_TYPE = "text/plain";

    /** Sample payload. */
    private static final String PAYLOAD = "reactive hello world";

    /** Second payload, for the overwrite case. */
    private static final String SECOND_PAYLOAD = "second payload";

    /** Key of an object that is never stored. */
    private static final String MISSING_KEY = "missing.txt";

    /** Root of the storage tree, per test. */
    @TempDir
    private Path root;

    /** The backend under test. */
    private ReactiveLocalFileStorage storage;

    @BeforeEach
    void setUp() {

        storage = new ReactiveLocalFileStorage(root);
    }

    @Test
    void shouldOfferTheInventoryOfTheObjectsItStored() {

        store(PAYLOAD);

        try (Stream<StoredObject> objects = storage.inventory().list(BUCKET)) {

            assertThat(objects).extracting(StoredObject::key).containsExactly(KEY);
        }
        storage.inventory().remove(BUCKET, KEY);
        assertThat(storage.inventory().stat(BUCKET, KEY)).isEmpty();
    }

    @Test
    void shouldRoundTripContentWhenStoredThenRetrieved() {

        final FileRef ref = store(PAYLOAD);

        assertThat(ref.bucket()).isEqualTo(BUCKET);
        assertThat(ref.key()).isEqualTo(KEY);

        final ReactiveFileContent content = block(storage.retrieve(ref));

        assertThat(content.contentType()).isEqualTo(CONTENT_TYPE);
        assertThat(readAll(content)).isEqualTo(PAYLOAD);
    }

    @Test
    void shouldOverwriteWhenStoringSameKeyTwice() {

        store(PAYLOAD);
        final FileRef ref = store(SECOND_PAYLOAD);

        assertThat(readAll(block(storage.retrieve(ref)))).isEqualTo(SECOND_PAYLOAD);
    }

    @Test
    void shouldSignalErrorWhenRetrievingMissingObject() {

        assertThatThrownBy(() -> block(storage.retrieve(new FileRef(BUCKET, MISSING_KEY))))
            .isInstanceOf(StoredObjectNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void shouldBeIdempotentWhenDeletingMissingObject() {

        JdkFlowAdapter.flowPublisherToFlux(storage.delete(new FileRef(BUCKET, MISSING_KEY))).then().block();

        assertThat(root.resolve(BUCKET).resolve(MISSING_KEY)).doesNotExist();
    }

    @Test
    void shouldRemoveObjectWhenDeleted() {

        final FileRef ref = store(PAYLOAD);

        JdkFlowAdapter.flowPublisherToFlux(storage.delete(ref)).then().block();

        assertThatThrownBy(() -> block(storage.retrieve(ref))).isInstanceOf(FileStorageException.class);
    }

    @Test
    void shouldRejectKeyThatEscapesStorageRoot() {

        final ReactiveFileStorageRequest escaping
            = ReactiveFileStorageRequest.of(BUCKET, "../../etc/passwd", CONTENT_TYPE, chunks(PAYLOAD));

        assertThatThrownBy(() -> block(storage.store(escaping))).isInstanceOf(FileStorageException.class)
            .hasMessageContaining("escapes the storage root");
    }

    private FileRef store(final String payload) {

        return block(storage.store(ReactiveFileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE, chunks(payload))));
    }

    private static Flow.Publisher<ByteBuffer> chunks(final String payload) {

        return JdkFlowAdapter
            .publisherToFlowPublisher(Mono.just(ByteBuffer.wrap(payload.getBytes(StandardCharsets.UTF_8))));
    }

    private static String readAll(final ReactiveFileContent content) {

        final Flux<ByteBuffer> flux = JdkFlowAdapter.flowPublisherToFlux(content.content());
        final StringBuilder builder = new StringBuilder();
        flux.toIterable().forEach(buffer -> builder.append(StandardCharsets.UTF_8.decode(buffer)));
        return builder.toString();
    }

    private static <T> T block(final Flow.Publisher<T> publisher) {

        return JdkFlowAdapter.flowPublisherToFlux(publisher).next().block();
    }
}
