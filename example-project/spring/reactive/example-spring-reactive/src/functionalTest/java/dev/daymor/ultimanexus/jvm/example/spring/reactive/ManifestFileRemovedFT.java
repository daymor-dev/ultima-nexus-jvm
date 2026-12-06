/*
 * Copyright (C) 2026 daymor.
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
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test of the removal announcement on the reactive stack: the generated {@code DELETE} of a manifest's
 * file publishes one {@link AttachmentRemoved} once the file is gone, and a refused or unfounded removal publishes
 * none.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestFileRemovedFT {

    /** The base path the {@code Manifest} entity is exposed at. */
    private static final String PATH = "/api/manifests/";

    /** The files sub-resource path segment. */
    private static final String FILES = "/files";

    /** The uploaded file's name. */
    private static final String FILENAME = "removed.txt";

    /** The uploaded file's bytes. */
    private static final byte[] CONTENT = "removed-attachment-payload".getBytes(StandardCharsets.UTF_8);

    /** The bucket the unnamed attachment stores into. */
    private static final String BUCKET = "manifest";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads the storage key recorded on the file row. */
    @Autowired
    private DatabaseClient database;

    /** The application's listener on removed files. */
    @Autowired
    private ManifestFileRemovals removals;

    /** The signed-in client. */
    private WebTestClient client;

    @BeforeEach
    void bindClient() {

        client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldAnnounceTheRemovedFileOnceWhenItsRemovalSucceeds() {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID fileId = upload(manifestId);
        final String key = storageKeyOf(fileId);

        // Act
        client.delete().uri(filePath(manifestId, fileId)).exchange().expectStatus().isNoContent();
        client.delete().uri(filePath(manifestId, fileId)).exchange().expectStatus().isNotFound();
        final List<AttachmentRemoved> announced = announcedFor(fileId);
        client.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(announced).as("announced once: the repeated removal found nothing")
            .singleElement()
            .satisfies(removed -> {

                assertThat(removed.isOf("Manifest", "files")).isTrue();
                assertThat(removed.ownerId()).isEqualTo(manifestId);
                assertThat(removed.file().filename()).isEqualTo(FILENAME);
                assertThat(removed.file().size()).isEqualTo(CONTENT.length);
                assertThat(removed.object().bucket()).isEqualTo(BUCKET);
                assertThat(removed.object().key()).isEqualTo(key);
            });
    }

    @Test
    void shouldAnnounceNothingWhenTheRemovalIsRefused() {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID fileId = upload(manifestId);
        final WebTestClient anonymous = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        // Act
        anonymous.delete()
            .uri(filePath(manifestId, fileId))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.UNAUTHORIZED);
        client.delete().uri(filePath(manifestId, UUID.randomUUID())).exchange().expectStatus().isNotFound();
        final List<AttachmentRemoved> announced = announcedFor(fileId);
        final byte[] kept = client.get()
            .uri(filePath(manifestId, fileId))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();
        client.delete().uri(filePath(manifestId, fileId)).exchange().expectStatus().isNoContent();
        client.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(announced).as("a refused removal announces nothing").isEmpty();
        assertThat(kept).as("the refused removal left the file in place").isEqualTo(CONTENT);
    }

    private List<AttachmentRemoved> announcedFor(final UUID fileId) {

        return removals.recent().stream().filter(removed -> removed.file().id().equals(fileId)).toList();
    }

    private String storageKeyOf(final UUID fileId) {

        return database.sql("SELECT storage_key FROM manifest_file WHERE id = :id")
            .bind("id", fileId)
            .map(row -> row.get("storage_key", String.class))
            .one()
            .block();
    }

    private static String filePath(final UUID manifestId, final UUID fileId) {

        return PATH + manifestId + FILES + "/" + fileId;
    }

    private UUID createManifest() {

        final ManifestView created = client.post()
            .uri("/api/manifests")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-REMOVED"))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ManifestView.class)
            .returnResult()
            .getResponseBody();

        assertThat(created).isNotNull();
        return created.id();
    }

    private UUID upload(final UUID manifestId) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new NamedContent()).filename(FILENAME).contentType(MediaType.TEXT_PLAIN);

        return client.post()
            .uri(PATH + manifestId + FILES)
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
     * The uploaded bytes, reporting the file name the multipart part carries.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedContent extends ByteArrayResource {

        /** Creates the resource over the uploaded bytes. */
        NamedContent() {

            super(CONTENT);
        }

        @Override
        public String getFilename() {

            return FILENAME;
        }
    }

    /**
     * The part of a manifest the test reads and writes.
     *
     * @param id        the identifier, absent on creation.
     * @param reference the manifest reference.
     */
    private record ManifestView(@Nullable UUID id, @Nullable String reference) {

    }
}
