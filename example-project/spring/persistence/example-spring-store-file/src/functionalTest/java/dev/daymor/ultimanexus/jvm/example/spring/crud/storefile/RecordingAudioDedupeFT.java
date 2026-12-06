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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for {@code @StoreFile(dedupe = CHECKSUM)}: a recording's {@code audio} is stored once
 * however many files carry the same bytes.
 *
 * <p>
 * Proves, against a running server, a real PostgreSQL database and the local object store, that two uploads of
 * identical bytes share one stored object, that deleting one file keeps the object for the other and deleting the
 * last removes it, that the listing exposes the content's SHA-256, and that uploads of the same bytes arriving
 * together still end with one object and one reference per upload.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The same configuration the generated suites of this application boot with, so the context is shared.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class RecordingAudioDedupeFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** The prefix of one recording's address. */
    private static final String PATH = COLLECTION + "/";

    /** The audio attachment's segment, with the slash that opens it. */
    private static final String AUDIO = "/audio";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The bucket the audio attachment stores into. */
    private static final String BUCKET = "recording_audio";

    /** The audio attachment's file table. */
    private static final String FILE_TABLE = "recording_audio_file";

    /** The audio attachment's ledger of shared objects. */
    private static final String BLOB_TABLE = "recording_audio_file_blob";

    /** How many uploads of the same bytes arrive together. */
    private static final int RACERS = 6;

    /** How many files the first test uploads, all of the same bytes. */
    private static final int SHARED_FILES = 3;

    /** The name of the first upload of a test. */
    private static final String FIRST_NAME = "one.mp3";

    /** The audio media type the uploads declare. */
    private static final MediaType AUDIO_TYPE = MediaType.valueOf("audio/mpeg");

    /** The filter on one content hash. */
    private static final String BY_HASH = " WHERE content_hash = ?";

    /** The filter on one owning recording. */
    private static final String BY_OWNER = " WHERE owner_id = ?";

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Reads the file table and the ledger directly. */
    @Autowired
    private JdbcTemplate jdbc;

    /** The object store the application writes to. */
    @Autowired
    private FileStoragePort storage;

    @Test
    void shouldStoreOneObjectForIdenticalBytesAndRemoveItWithTheLastFile() throws NoSuchAlgorithmException {

        // Arrange
        final byte[] song = song();
        final String checksum = sha256(song);
        final UUID first = createRecording();
        final UUID second = createRecording();

        // Act
        final UUID firstFile = upload(first, FIRST_NAME, song);
        final UUID secondFile = upload(second, "two.mp3", song);
        final UUID thirdFile = upload(second, "three.mp3", song);
        final String key = onlyKeyOf(first, second);
        final List<Object> listed = checksums(second);
        final int referencesWhileShared = references(checksum);

        delete(first, firstFile);
        delete(second, secondFile);
        final boolean keptWhileReferenced = exists(key);
        delete(second, thirdFile);
        final boolean keptAfterLastDelete = exists(key);

        // Assert
        assertThat(referencesWhileShared).as("one reference per file").isEqualTo(SHARED_FILES);
        assertThat(listed).as("the listing exposes the SHA-256 of the content").containsOnly(checksum);
        assertThat(keptWhileReferenced).as("deleting a file keeps the object another file still uses").isTrue();
        assertThat(keptAfterLastDelete).as("deleting the last file removes the object").isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + BLOB_TABLE + BY_HASH, Long.class, checksum))
            .as("the ledger forgets content nothing references")
            .isZero();
        delete(first);
        delete(second);
    }

    @Test
    void shouldStoreDifferentBytesAsSeparateObjects() {

        // Arrange
        final UUID recording = createRecording();

        // Act
        final UUID oneFile = upload(recording, FIRST_NAME, song());
        final UUID otherFile = upload(recording, "other.mp3", song());
        final long objects = jdbc.queryForObject("SELECT count(DISTINCT storage_key) FROM " + FILE_TABLE + BY_OWNER,
            Long.class, recording);
        delete(recording, oneFile);
        delete(recording, otherFile);
        delete(recording);

        // Assert
        assertThat(objects).isEqualTo(2L);
    }

    @Test
    void shouldLeaveOneObjectAndOneReferencePerUploadWhenTheSameBytesArriveTogether()
        throws InterruptedException, ExecutionException, NoSuchAlgorithmException {

        // Arrange
        final byte[] song = song();
        final UUID recording = createRecording();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<UUID>> uploads = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            final String filename = "racer-" + racer + ".mp3";
            uploads.add(() -> {

                start.await();

                return upload(recording, filename, song);
            });
        }

        // Act
        final List<UUID> files = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<UUID> file: executor.invokeAll(uploads)) {

                files.add(file.get());
            }
        }
        final String key = onlyKeyOf(recording);
        final int references = references(sha256(song));
        files.forEach(file -> delete(recording, file));
        final boolean kept = exists(key);
        delete(recording);

        // Assert
        assertThat(files).hasSize(RACERS);
        assertThat(references).as("one reference per upload, on the one object").isEqualTo(RACERS);
        assertThat(kept).as("the object goes with the last of the files").isFalse();
    }

    private String onlyKeyOf(final UUID... recordings) {

        final List<String> keys = new ArrayList<>();

        for (final UUID recording: recordings) {

            keys.addAll(jdbc.queryForList("SELECT DISTINCT storage_key FROM " + FILE_TABLE + BY_OWNER, String.class,
                recording));
        }
        assertThat(keys.stream().distinct()).as("every file points at the same stored object").hasSize(1);

        return keys.getFirst();
    }

    private int references(final String checksum) {

        return Objects
            .requireNonNull(jdbc.queryForObject("SELECT refs FROM " + BLOB_TABLE + BY_HASH, Integer.class, checksum));
    }

    private boolean exists(final String key) {

        try {

            storage.retrieve(new FileRef(BUCKET, key)).close();

            return true;
        } catch (final FileStorageException missing) {

            return false;
        }
    }

    private List<Object> checksums(final UUID recording) {

        final List<?> listed = Objects.requireNonNull(client.get()
            .uri(PATH + recording + AUDIO)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(List.class)
            .returnResult()
            .getResponseBody());

        return listed.stream().map(file -> ((Map<?, ?>) file).get("checksum")).collect(Collectors.toList());
    }

    private UUID upload(final UUID recording, final String filename, final byte[] content) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new ByteArrayResource(content)).filename(filename).contentType(AUDIO_TYPE);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return Objects.requireNonNull(client.post()
            .uri(PATH + recording + AUDIO)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private void delete(final UUID recording, final UUID file) {

        client.delete().uri(PATH + recording + AUDIO + "/" + file).exchange().expectStatus().isNoContent();
    }

    // The recordings live in the table the generated suites page through, in a shared context, so each test
    // removes what it created.
    private void delete(final UUID recording) {

        client.delete().uri(PATH + recording).exchange().expectStatus().isNoContent();
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Dedupe story"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    // Unique per call, so a test never shares an object with another one running in the same database.
    private static byte[] song() {

        return ("a song nobody has heard before " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
    }

    private static String sha256(final byte[] content) throws NoSuchAlgorithmException {

        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }
}
