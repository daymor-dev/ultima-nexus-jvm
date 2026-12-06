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

package dev.daymor.ultimanexus.jvm.infrastructure.file.dedupe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileWrites;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileStorage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving deduplicated uploads end with one stored object, against a live PostgreSQL ledger
 * and the local-filesystem object store.
 *
 * <p>
 * The concurrent cases are the reason the ledger exists: callers race to store the same bytes, and the database's
 * primary key on the checksum — not any lock in the application — must leave exactly one object and one reference
 * per upload.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@Import(DeduplicatedUploadIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DeduplicatedUploadIT {

    /** The ledger table of the probe attachment. */
    private static final String TABLE = "track_audio_file_blob";

    /** The bucket of the probe attachment. */
    private static final String BUCKET = "track_audio";

    /** The name of the first probe file. */
    private static final String FIRST_FILE = "one.mp3";

    /** The name of the second probe file. */
    private static final String SECOND_FILE = "two.mp3";

    /** The extension of the probe files. */
    private static final String MP3 = ".mp3";

    /** How many uploads race. */
    private static final int RACERS = 8;

    /** The bytes every identical upload carries. */
    private static final byte[] SONG = "the same song".getBytes(StandardCharsets.UTF_8);

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The object store the uploads go to. */
    private LocalFileStorage storage;

    /** The ledger under test. */
    private JdbcContentBlobs blobs;

    /** The directory the object store writes under. */
    private Path root;

    @BeforeEach
    void setUp(@TempDir final Path directory) {

        jdbc.getJdbcOperations()
            .execute("CREATE TABLE IF NOT EXISTS "
                + TABLE
                + " (content_hash VARCHAR PRIMARY KEY, storage_key VARCHAR NOT NULL, refs INTEGER NOT NULL)");
        jdbc.getJdbcOperations().execute("DELETE FROM " + TABLE);
        root = directory;
        storage = new LocalFileStorage(directory);
        blobs = new JdbcContentBlobs(jdbc, TABLE);
    }

    @Test
    void shouldStoreOneObjectForTwoUploadsOfTheSameBytes() throws IOException {

        final StoredContent first = upload(FIRST_FILE, SONG);
        final StoredContent second = upload(SECOND_FILE, SONG);

        assertThat(second.key()).isEqualTo(first.key());
        assertThat(objects()).hasSize(1);
        assertThat(references(first.checksum())).isEqualTo(2);
    }

    @Test
    void shouldKeepTheObjectUntilTheLastReferenceIsReleased() throws IOException {

        final StoredContent first = upload(FIRST_FILE, SONG);
        upload(SECOND_FILE, SONG);

        final boolean afterFirst = blobs.release(first.checksum());
        final long keptAfterFirst = objects().size();
        final boolean afterSecond = blobs.release(first.checksum());

        assertThat(List.of(afterFirst, afterSecond)).containsExactly(false, true);
        assertThat(keptAfterFirst).isEqualTo(1L);
        assertThat(jdbc.getJdbcOperations().queryForObject("SELECT count(*) FROM " + TABLE, Long.class)).isZero();
    }

    @Test
    void shouldLeaveOneObjectAndOneReferencePerUploadWhenTheSameBytesArriveTogether()
        throws InterruptedException, ExecutionException, IOException {

        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<StoredContent>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            final String filename = "racer-" + racer + MP3;
            racers.add(() -> {

                start.await();

                return upload(filename, SONG);
            });
        }
        final List<StoredContent> stored = runAll(racers);

        assertThat(stored).extracting(StoredContent::key).containsOnly(stored.getFirst().key());
        assertThat(objects()).as("one object however the uploads interleaved").hasSize(1);
        assertThat(references(stored.getFirst().checksum())).isEqualTo(RACERS);
    }

    @Test
    void shouldNeverDeleteAnObjectAnotherUploadStillUsesWhenRemovalsAndUploadsInterleave()
        throws InterruptedException, ExecutionException, IOException {

        final StoredContent seeded = upload("seed" + MP3, SONG);
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<StoredContent>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            final String filename = "churn-" + racer + MP3;
            racers.add(() -> {

                start.await();
                final StoredContent mine = upload(filename, SONG);

                if (blobs.release(mine.checksum())) {

                    storage.delete(new FileRef(BUCKET, mine.key()));
                }

                return mine;
            });
        }
        runAll(racers);

        assertThat(objects()).as("the seeded upload still holds the object").hasSize(1);
        assertThat(references(seeded.checksum())).isEqualTo(1);
    }

    private StoredContent upload(final String filename, final byte[] content) {

        return new FileWrites().storeDeduplicated(storage, BUCKET,
            UploadedFile.ofBytes(filename, "audio/mpeg", content), blobs);
    }

    private int references(final String checksum) {

        return jdbc.getJdbcOperations()
            .queryForObject("SELECT refs FROM " + TABLE + " WHERE content_hash = ?", Integer.class, checksum);
    }

    private List<Path> objects() throws IOException {

        try (Stream<Path> files = Files.walk(root)) {

            return files.filter(Files::isRegularFile).toList();
        }
    }

    private static <T> List<T> runAll(final List<Callable<T>> tasks) throws InterruptedException, ExecutionException {

        try (ExecutorService pool = Executors.newFixedThreadPool(tasks.size())) {

            final List<T> results = new ArrayList<>();

            for (final Future<T> future: pool.invokeAll(tasks)) {

                results.add(future.get());
            }

            return results;
        }
    }

    /**
     * Starts the PostgreSQL container the ledger lives in.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class ContainerConfig {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {

            return new PostgreSQLContainer("postgres:18-alpine");
        }
    }
}
