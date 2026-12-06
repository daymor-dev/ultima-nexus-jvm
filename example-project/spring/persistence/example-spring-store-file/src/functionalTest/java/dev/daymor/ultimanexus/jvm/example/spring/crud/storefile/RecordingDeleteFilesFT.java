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
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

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
 * End-to-end functional test for deleting an entity that declares {@code @StoreFile}: the recording's audio rows
 * and the objects only it used go with it, and an object another recording still uses stays.
 *
 * <p>
 * Proves, against a running server, a real PostgreSQL database and the local object store, that
 * {@code DELETE /api/recordings/{id}} removes the recording's file rows, deletes the objects no other file
 * uses once the delete has committed, keeps the object a second recording shares, and gives the ledger back
 * the deleted recording's references.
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
class RecordingDeleteFilesFT {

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

    /** The audio media type the uploads declare. */
    private static final MediaType AUDIO_TYPE = MediaType.valueOf("audio/mpeg");

    /** The filename the shared upload carries. */
    private static final String SHARED_NAME = "shared.mp3";

    /** The start of a row count over a table. */
    private static final String COUNT_FROM = "SELECT count(*) FROM ";

    /** The filter on one content hash. */
    private static final String BY_HASH = " WHERE content_hash = ?";

    /** The start of a storage key query over a table. */
    private static final String KEYS_FROM = "SELECT storage_key FROM ";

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
    void shouldRemoveTheFileRowsAndTheUnsharedObjectsWhenTheRecordingIsDeleted() throws NoSuchAlgorithmException {

        // Arrange
        final byte[] shared = song();
        final byte[] onlyDeleted = song();
        final UUID deleted = createRecording();
        final UUID staying = createRecording();
        upload(deleted, SHARED_NAME, shared);
        upload(deleted, "only.mp3", onlyDeleted);
        final UUID stayingFile = upload(staying, SHARED_NAME, shared);
        final String sharedKey = keyOf(staying);
        final String onlyKey = onlyKeyOf(deleted, sharedKey);
        final String sharedChecksum = sha256(shared);

        // Act
        delete(deleted);

        // Assert
        assertThat(fileRows(deleted)).as("the deleted recording's file rows").isZero();
        assertThat(exists(onlyKey)).as("the object only the deleted recording used").isFalse();
        assertThat(exists(sharedKey)).as("the object the other recording still uses").isTrue();
        assertThat(references(sharedChecksum)).as("the deleted recording's reference is given back").isOne();
        assertThat(ledgerRows(sha256(onlyDeleted))).as("the ledger forgets content nothing references").isZero();
        client.get().uri(PATH + staying + AUDIO + "/" + stayingFile).exchange().expectStatus().isOk();

        delete(staying);

        assertThat(exists(sharedKey)).as("the object goes with the last recording that used it").isFalse();
        assertThat(ledgerRows(sharedChecksum)).isZero();
    }

    @Test
    void shouldDeleteRecordingThatHasNoFiles() {

        // Arrange
        final UUID recording = createRecording();

        // Act / Assert
        delete(recording);
        assertThat(fileRows(recording)).isZero();
    }

    private long fileRows(final UUID recording) {

        return Objects.requireNonNull(jdbc.queryForObject(COUNT_FROM + FILE_TABLE + BY_OWNER, Long.class, recording));
    }

    private long ledgerRows(final String checksum) {

        return Objects.requireNonNull(jdbc.queryForObject(COUNT_FROM + BLOB_TABLE + BY_HASH, Long.class, checksum));
    }

    private int references(final String checksum) {

        return Objects
            .requireNonNull(jdbc.queryForObject("SELECT refs FROM " + BLOB_TABLE + BY_HASH, Integer.class, checksum));
    }

    private String keyOf(final UUID recording) {

        return Objects.requireNonNull(jdbc.queryForObject(KEYS_FROM + FILE_TABLE + BY_OWNER, String.class, recording));
    }

    private String onlyKeyOf(final UUID recording, final String exceptKey) {

        final List<String> keys = jdbc.queryForList(KEYS_FROM + FILE_TABLE + BY_OWNER + " AND storage_key <> ?",
            String.class, recording, exceptKey);

        assertThat(keys).as("the object only the deleted recording has").hasSize(1);

        return keys.getFirst();
    }

    private boolean exists(final String key) {

        try {

            storage.retrieve(new FileRef(BUCKET, key)).close();

            return true;
        } catch (final FileStorageException missing) {

            return false;
        }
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

    private void delete(final UUID recording) {

        client.delete().uri(PATH + recording).exchange().expectStatus().isNoContent();
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Delete story"))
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
