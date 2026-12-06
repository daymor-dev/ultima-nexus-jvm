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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the generated removal of a file announces {@link AttachmentRemoved} on the servlet stack, on JPA
 * ({@code Manual}) and jOOQ ({@code Brochure}), for deduplicating attachments: once when the removal succeeds, with
 * the recorded checksum and storage key, and never when the caller lacks the role the route requires, nor for the
 * files that go with their owner when the owner is deleted.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class OwnedFileRemovedFT {

    /** The role the routes require. */
    private static final String USER = "USER";

    /** The subject owning the files. */
    private static final String OWNER = "file-removal-owner";

    /** The files segment of an entity's address. */
    private static final String FILES = "/files/";

    /** The JPA and the jOOQ store the files are kept for. */
    private static final List<Store> STORES = List.of(new Store("/api/manuals", "Manual", "manual_file", "manual"),
        new Store("/api/brochures", "Brochure", "brochure_file", "brochure"));

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads the file rows directly. */
    @Autowired
    private JdbcTemplate jdbc;

    /** The application's listener on removed files. */
    @Autowired
    private RemovedFileLog log;

    @Test
    void shouldAnnounceTheRemovedFileOnceWhenItsOwnerRemovesIt() {

        STORES.forEach(this::verifyAnnouncedOnce);
    }

    @Test
    void shouldAnnounceNothingWhenTheCallerLacksTheRole() {

        STORES.forEach(this::verifyRefusalAnnouncesNothing);
    }

    private void verifyAnnouncedOnce(final Store store) {

        // Arrange
        final UUID entity = create(store);
        final UUID file = upload(store, entity);
        final Map<String, Object> row = jdbc.queryForMap(
            "SELECT source_id, storage_key, content_hash FROM %s WHERE id = ?".formatted(store.fileTable()), file);

        // Act
        clientFor(USER).delete().uri(fileUri(store, entity, file)).exchange().expectStatus().isNoContent();
        clientFor(USER).delete().uri(fileUri(store, entity, file)).exchange().expectStatus().isNotFound();
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(store, entity);

        // Assert
        assertThat(announced).as("%s: announced once", store.collection()).singleElement().satisfies(removed -> {

            assertThat(removed.isOf(store.entity(), "files")).isTrue();
            assertThat(removed.ownerId()).isEqualTo(entity);
            assertThat(removed.uploadId()).isEqualTo(row.get("source_id"));
            assertThat(removed.file().checksum()).isEqualTo(row.get("content_hash"));
            assertThat(removed.object().bucket()).isEqualTo(store.bucket());
            assertThat(removed.object().key()).isEqualTo(row.get("storage_key"));
        });
    }

    private void verifyRefusalAnnouncesNothing(final Store store) {

        // Arrange
        final UUID entity = create(store);
        final UUID file = upload(store, entity);

        // Act
        clientFor("GUEST").delete()
            .uri(fileUri(store, entity, file))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.FORBIDDEN);
        final long rows = Objects.requireNonNull(
            jdbc.queryForObject("SELECT count(*) FROM %s WHERE id = ?".formatted(store.fileTable()), Long.class, file));
        remove(store, entity);
        final List<AttachmentRemoved> announced = announcedFor(file);

        // Assert
        assertThat(rows).as("%s: the refused removal kept the file", store.collection()).isOne();
        assertThat(announced)
            .as("%s: neither the refused removal nor the owner's deletion announces the file", store.collection())
            .isEmpty();
    }

    // The rows live in tables the generated suites read too, so each case removes what it created.
    private void remove(final Store store, final UUID entity) {

        clientFor(USER).delete().uri(store.collection() + '/' + entity).exchange().expectStatus().is2xxSuccessful();
    }

    private List<AttachmentRemoved> announcedFor(final UUID file) {

        return log.recent().stream().filter(removed -> removed.file().id().equals(file)).toList();
    }

    private static String fileUri(final Store store, final UUID entity, final UUID file) {

        return store.collection() + '/' + entity + FILES + file;
    }

    private UUID upload(final Store store, final UUID entity) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder
            .part("file",
                new ByteArrayResource(("removal probe " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8)))
            .filename(UUID.randomUUID() + ".bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return Objects.requireNonNull(clientFor(USER).post()
            .uri(store.collection() + '/' + entity + "/files")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private UUID create(final Store store) {

        final Map<String,
            Object> created = clientFor(USER).post()
                .uri(store.collection())
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"file removal probe\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return UUID.fromString(String.valueOf(Objects.requireNonNull(created).get("id")));
    }

    private RestTestClient clientFor(final String role) {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject(OWNER, role))
            .build();
    }

    /**
     * One store's attachment.
     *
     * @param collection the entity's collection.
     * @param entity     the entity's simple name.
     * @param fileTable  the attachment's file table.
     * @param bucket     the bucket the objects are stored in.
     */
    private record Store(String collection, String entity, String fileTable, String bucket) {

    }
}
