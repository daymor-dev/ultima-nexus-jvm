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

package dev.daymor.ultimanexus.jvm.infrastructure.file.local;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link LocalFileStorage}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LocalFileStorageTest {

    /** Sample bucket name. */
    private static final String BUCKET = "invoices";

    /** Sample object key. */
    private static final String KEY = "2026/inv-1.pdf";

    /** Sample content type. */
    private static final String CONTENT_TYPE = "application/pdf";

    /** Sample payload. */
    private static final String PAYLOAD = "hello world";

    /** Second payload, for the overwrite case. */
    private static final String SECOND_PAYLOAD = "second";

    /** Key of an object that is never stored. */
    private static final String MISSING_KEY = "missing.pdf";

    /** Root of the storage tree, per test. */
    @TempDir
    private Path root;

    /** The backend under test. */
    private LocalFileStorage storage;

    @BeforeEach
    void setUp() {

        storage = new LocalFileStorage(root);
    }

    @Test
    void shouldOfferTheInventoryOfTheObjectsItStored() {

        storage.store(FileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE,
            new ByteArrayInputStream(PAYLOAD.getBytes(StandardCharsets.UTF_8))));

        try (Stream<StoredObject> objects = storage.inventory().list(BUCKET)) {

            assertThat(objects).extracting(StoredObject::key).containsExactly(KEY);
        }
        storage.inventory().remove(BUCKET, KEY);
        assertThat(storage.inventory().stat(BUCKET, KEY)).isEmpty();
    }

    @Test
    void shouldRoundTripContentWhenStoredThenRetrieved() throws IOException {

        final FileRef ref = storage.store(request(PAYLOAD));

        assertThat(ref.bucket()).isEqualTo(BUCKET);
        assertThat(ref.key()).isEqualTo(KEY);

        try (FileContent content = storage.retrieve(ref)) {

            assertThat(content.size()).isEqualTo((long) PAYLOAD.getBytes(StandardCharsets.UTF_8).length);
            assertThat(new String(content.content().readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(PAYLOAD);
        }
    }

    @Test
    void shouldOverwriteWhenStoringSameKeyTwice() throws IOException {

        storage.store(request(PAYLOAD));
        final FileRef ref = storage.store(request(SECOND_PAYLOAD));

        try (FileContent content = storage.retrieve(ref)) {

            assertThat(new String(content.content().readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(SECOND_PAYLOAD);
        }
    }

    @Test
    void shouldThrowWhenRetrievingMissingObject() {

        assertThatThrownBy(() -> storage.retrieve(new FileRef(BUCKET, MISSING_KEY)))
            .isInstanceOf(StoredObjectNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void shouldBeIdempotentWhenDeletingMissingObject() {

        storage.delete(new FileRef(BUCKET, MISSING_KEY));

        assertThat(root.resolve(BUCKET).resolve(MISSING_KEY)).doesNotExist();
    }

    @Test
    void shouldRemoveObjectWhenDeleted() {

        final FileRef ref = storage.store(request(PAYLOAD));

        storage.delete(ref);

        assertThatThrownBy(() -> storage.retrieve(ref)).isInstanceOf(FileStorageException.class);
    }

    @Test
    void shouldRejectKeyThatEscapesStorageRoot() {

        final FileStorageRequest escaping
            = FileStorageRequest.of(BUCKET, "../../etc/passwd", CONTENT_TYPE, stream(PAYLOAD));

        assertThatThrownBy(() -> storage.store(escaping)).isInstanceOf(FileStorageException.class)
            .hasMessageContaining("escapes the storage root");
    }

    private static FileStorageRequest request(final String payload) {

        return FileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE, stream(payload));
    }

    private static InputStream stream(final String payload) {

        return new ByteArrayInputStream(payload.getBytes(StandardCharsets.UTF_8));
    }
}
