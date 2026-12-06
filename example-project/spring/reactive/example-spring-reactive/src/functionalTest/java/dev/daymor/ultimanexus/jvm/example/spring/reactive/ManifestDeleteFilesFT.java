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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for deleting a reactive entity that declares {@code @StoreFile}: the manifest's file
 * rows and stored objects go with it.
 *
 * <p>
 * Uploads two files to a {@code Manifest}, deletes the manifest and asserts, against a real PostgreSQL database
 * and the local object store, that its file rows are gone and that its objects were deleted once the delete had
 * committed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestDeleteFilesFT {

    /** The base path the {@code Manifest} entity is exposed at. */
    private static final String PATH = "/api/manifests";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The bucket the unnamed attachment stores into. */
    private static final String BUCKET = "manifest";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads the file rows directly. */
    @Autowired
    private DatabaseClient database;

    /** The object store the application writes to. */
    @Autowired
    private ReactiveFileStoragePort storage;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldRemoveTheFileRowsAndObjectsWhenTheManifestIsDeleted() {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID first = uploadFile(manifestId, "first.txt");
        final UUID second = uploadFile(manifestId, "second.txt");
        final List<String> keys = List.of(keyOf(first), keyOf(second));

        // Act
        webTestClient.delete().uri(PATH + "/" + manifestId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(fileRows(manifestId)).as("the manifest's file rows").isZero();

        for (final String key: keys) {

            assertThat(exists(key)).as("the object %s", key).isFalse();
        }
    }

    @Test
    void shouldKeepTheFilesOfManifestThatIsNotDeleted() {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID other = createManifest();
        final UUID kept = uploadFile(other, "kept.txt");
        uploadFile(manifestId, "gone.txt");

        // Act
        webTestClient.delete().uri(PATH + "/" + manifestId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(fileRows(other)).as("the other manifest's file rows").isOne();
        assertThat(exists(keyOf(kept))).as("the other manifest's object").isTrue();
        webTestClient.delete().uri(PATH + "/" + other).exchange().expectStatus().isNoContent();
    }

    private long fileRows(final UUID manifestId) {

        final Long rows = database.sql("SELECT count(*) AS total FROM manifest_file WHERE owner_id = :owner")
            .bind("owner", manifestId)
            .map(row -> row.get("total", Long.class))
            .one()
            .block();

        return Objects.requireNonNullElse(rows, 0L);
    }

    private String keyOf(final UUID file) {

        return database.sql("SELECT storage_key FROM manifest_file WHERE id = :id")
            .bind("id", file)
            .map(row -> row.get("storage_key", String.class))
            .one()
            .block();
    }

    private boolean exists(final String key) {

        return Boolean.TRUE.equals(ReactorFlow.toMono(storage.retrieve(new FileRef(BUCKET, key)))
            .map(content -> true)
            .onErrorResume(missing -> Mono.just(false))
            .defaultIfEmpty(false)
            .block());
    }

    private UUID createManifest() {

        final ManifestView created = webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-1"))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ManifestView.class)
            .returnResult()
            .getResponseBody();

        assertThat(created).isNotNull();
        return created.id();
    }

    private UUID uploadFile(final UUID manifestId, final String filename) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder
            .part(PART,
                new NamedByteArrayResource(("payload " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8), filename))
            .filename(filename);

        return webTestClient.post()
            .uri(PATH + "/" + manifestId + "/files")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody();
    }

    /**
     * A byte-array resource that reports a filename, so the multipart part carries a name.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedByteArrayResource extends ByteArrayResource {

        /** The filename the part carries. */
        private final String filename;

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes    the file bytes.
         * @param filename the filename the part carries.
         */
        NamedByteArrayResource(final byte[] bytes, final String filename) {

            super(bytes);
            this.filename = filename;
        }

        @Override
        public String getFilename() {

            return filename;
        }

        @Override
        public boolean equals(final Object other) {

            return other instanceof NamedByteArrayResource named
                && super.equals(named)
                && filename.equals(named.filename);
        }

        @Override
        public int hashCode() {

            return Objects.hash(super.hashCode(), filename);
        }
    }

    /**
     * Minimal view of a {@code Manifest} response body for serialization in the test client.
     *
     * @param id        The manifest id (absent on create requests).
     * @param reference The manifest reference.
     */
    private record ManifestView(@Nullable UUID id, @Nullable String reference) {}
}
