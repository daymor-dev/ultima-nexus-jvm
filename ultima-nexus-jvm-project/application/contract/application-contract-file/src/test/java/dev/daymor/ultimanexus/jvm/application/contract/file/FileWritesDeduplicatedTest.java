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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FileWrites#storeDeduplicated}, which stores an upload once however many times its
 * bytes arrive.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileWritesDeduplicatedTest {

    /** The bucket the probes write into. */
    private static final String BUCKET = "track_audio";

    /** The name of the first probe file. */
    private static final String FIRST_FILE = "a.mp3";

    /** The name of the second probe file. */
    private static final String SECOND_FILE = "b.mp3";

    /** The probe files' content type. */
    private static final String AUDIO = "audio/mpeg";

    /** The probe files' content. */
    private static final String SONG_TEXT = "song";

    /** The tenant the prefix probes upload as. */
    private static final String ACME = "acme";

    /** What every key of that tenant starts with. */
    private static final String ACME_PREFIX = "acme/";

    /** The length of a SHA-256 checksum written in hexadecimal. */
    private static final int SHA_256_HEX_LENGTH = 64;

    @Test
    void shouldStoreOneObjectForTwoUploadsOfTheSameBytes() {

        final MemoryStorage storage = new MemoryStorage();
        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();

        final StoredContent first = new FileWrites().storeDeduplicated(storage, BUCKET, song(FIRST_FILE), blobs);
        final StoredContent second = new FileWrites().storeDeduplicated(storage, BUCKET, song(SECOND_FILE), blobs);

        assertThat(second.key()).isEqualTo(first.key());
        assertThat(second.checksum()).isEqualTo(first.checksum());
        assertThat(storage.objects).containsOnlyKeys(first.key());
        assertThat(blobs.referencesTo(first.checksum())).isEqualTo(2);
    }

    @Test
    void shouldStoreTwoObjectsForDifferentBytes() {

        final MemoryStorage storage = new MemoryStorage();
        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();

        final StoredContent first = new FileWrites().storeDeduplicated(storage, BUCKET, song(FIRST_FILE), blobs);
        final StoredContent second = new FileWrites().storeDeduplicated(storage, BUCKET,
            UploadedFile.ofBytes(SECOND_FILE, AUDIO, "other".getBytes(StandardCharsets.UTF_8)), blobs);

        assertThat(storage.objects).containsOnlyKeys(first.key(), second.key());
        assertThat(second.checksum()).isNotEqualTo(first.checksum());
    }

    @Test
    void shouldHashTheBytesWhileTheyAreStoredWithoutReadingThemTwice() {

        final AtomicInteger opened = new AtomicInteger();
        final byte[] bytes = SONG_TEXT.getBytes(StandardCharsets.UTF_8);
        final UploadedFile counted = new UploadedFile(FIRST_FILE, AUDIO, bytes.length, () -> {

            opened.incrementAndGet();

            return new ByteArrayInputStream(bytes);
        });

        final StoredContent stored
            = new FileWrites().storeDeduplicated(new MemoryStorage(), BUCKET, counted, new InMemoryContentBlobs());

        assertThat(opened).hasValue(1);
        assertThat(stored.checksum()).hasSize(SHA_256_HEX_LENGTH).matches("[0-9a-f]+");
    }

    @Test
    void shouldKeepTheSharedObjectWhenOneOfTwoUploadsIsUndone() {

        final MemoryStorage storage = new MemoryStorage();
        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        final StoredContent first = new FileWrites().storeDeduplicated(storage, BUCKET, song(FIRST_FILE), blobs);
        final FileWrites second = new FileWrites();
        second.storeDeduplicated(storage, BUCKET, song(SECOND_FILE), blobs);

        second.undoSteps().forEach(Runnable::run);

        assertThat(storage.objects).containsOnlyKeys(first.key());
        assertThat(blobs.referencesTo(first.checksum())).isEqualTo(1);
    }

    @Test
    void shouldRemoveTheObjectWhenTheOnlyUploadIsUndone() {

        final MemoryStorage storage = new MemoryStorage();
        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        final FileWrites only = new FileWrites();
        final StoredContent stored = only.storeDeduplicated(storage, BUCKET, song(FIRST_FILE), blobs);

        only.undoSteps().forEach(Runnable::run);

        assertThat(storage.objects).isEmpty();
        assertThat(blobs.referencesTo(stored.checksum())).isZero();
    }

    @Test
    void shouldStartEveryKeyWithTheTenantsPrefix() {

        final MemoryStorage storage = new MemoryStorage();
        final FileWrites writes = new FileWrites(ACME);

        final String plain = writes.store(storage, BUCKET, song(FIRST_FILE));
        final StoredContent deduplicated
            = writes.storeDeduplicated(storage, BUCKET, song(SECOND_FILE), new InMemoryContentBlobs());

        assertThat(plain).startsWith(ACME_PREFIX);
        assertThat(deduplicated.key()).startsWith(ACME_PREFIX);
        assertThat(new FileWrites().store(storage, BUCKET, song(FIRST_FILE))).doesNotContain("/");
    }

    @Test
    void shouldShareNoObjectBetweenTwoTenantsUploadingTheSameBytes() {

        final MemoryStorage storage = new MemoryStorage();
        final InMemoryContentBlobs acmeLedger = new InMemoryContentBlobs();
        final InMemoryContentBlobs globexLedger = new InMemoryContentBlobs();

        final StoredContent acme
            = new FileWrites(ACME).storeDeduplicated(storage, BUCKET, song(FIRST_FILE), acmeLedger);
        final StoredContent globex
            = new FileWrites("globex").storeDeduplicated(storage, BUCKET, song(FIRST_FILE), globexLedger);

        assertThat(globex.key()).isNotEqualTo(acme.key()).startsWith("globex/");
        assertThat(storage.objects).containsOnlyKeys(acme.key(), globex.key());
        assertThat(acmeLedger.referencesTo(acme.checksum())).isEqualTo(1);
        assertThat(globexLedger.referencesTo(globex.checksum())).isEqualTo(1);
    }

    private static UploadedFile song(final String filename) {

        return UploadedFile.ofBytes(filename, AUDIO, SONG_TEXT.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * A storage port keeping the bytes it is given, reading each stream to its end like a real store.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class MemoryStorage implements FileStoragePort {

        /** The objects held, by key. */
        private final Map<String, byte[]> objects = new LinkedHashMap<>();

        @Override
        public FileRef store(final FileStorageRequest request) {

            try {

                objects.put(request.key(), request.content().readAllBytes());
            } catch (final IOException exception) {

                throw new FileStorageException("Failed to read the probe content", exception);
            }

            return new FileRef(request.bucket(), request.key());
        }

        @Override
        public FileContent retrieve(final FileRef ref) {

            return new FileContent(new ByteArrayInputStream(objects.get(ref.key())), AUDIO, null);
        }

        @Override
        public FileContent retrieve(final FileRef ref, final ByteRange range) {

            return retrieve(ref);
        }

        @Override
        public void delete(final FileRef ref) {

            objects.remove(ref.key());
        }
    }
}
