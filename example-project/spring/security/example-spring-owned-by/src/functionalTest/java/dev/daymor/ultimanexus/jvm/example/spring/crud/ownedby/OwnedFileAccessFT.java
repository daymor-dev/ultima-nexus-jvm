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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, on the servlet stack, on JPA ({@code Manual}) and jOOQ ({@code Brochure}), that the files of an
 * {@code @OwnedBy} row are exactly as visible as the row.
 *
 * <p>
 * Both subjects hold the role the routes require, so only the owner predicate separates them. Another subject gets
 * {@code 404} on every file route of a row that is not theirs (the listing, a download, a byte range, an upload, a
 * removal), exactly what a row that does not exist answers, and the many-owner lookup lists nothing for it, as for a
 * missing row; a refused write stores and announces nothing. The owner keeps every route. A row nobody owns is
 * shared: every subject reads its files, and only an {@code ADMIN}, the role {@code @OwnedBy(sharedRoles)} names,
 * may add or remove one.
 * </p>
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
class OwnedFileAccessFT {

    /** The role the routes require. */
    private static final String USER = "USER";

    /** The role that may write the shared rows. */
    private static final String ADMIN = "ADMIN";

    /** The subject owning the files. */
    private static final String OWNER = "file-access-owner";

    /** Another subject, holding the same role. */
    private static final String STRANGER = "file-access-stranger";

    /** The administrator. */
    private static final String ADMINISTRATOR = "file-access-admin";

    /** The files segment of an entity's address. */
    private static final String FILES = "/files";

    /** The first bytes of a file, asked for as a range. */
    private static final String FIRST_BYTES = "bytes=0-3";

    /** The JPA and the jOOQ store. */
    private static final List<Store> STORES
        = List.of(new Store("/api/manuals", "manual_file"), new Store("/api/brochures", "brochure_file"));

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Types a list of stored files. */
    private static final ParameterizedTypeReference<List<StoredFile>> STORED_FILES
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
    void shouldAnswerEveryFileRouteOfAnotherSubjectsRowAsForMissingOne() {

        STORES.forEach(this::verifyStrangerGetsNotFound);
    }

    @Test
    void shouldStoreAndAnnounceNothingForRefusedWrites() {

        STORES.forEach(this::verifyRefusedWritesLeaveNoTrace);
    }

    @Test
    void shouldLetEverySubjectReadSharedRowButOnlyAdminWriteIt() {

        STORES.forEach(this::verifySharedRow);
    }

    private void verifyStrangerGetsNotFound(final Store store) {

        // Arrange
        final RestTestClient owner = clientFor(OWNER, USER);
        final RestTestClient stranger = clientFor(STRANGER, USER);
        final UUID row = create(owner, store);
        final UUID file = upload(owner, store, row);
        final UUID missing = UUID.randomUUID();

        // Act
        final List<HttpStatus> strangers = List.of(get(stranger, store, row + FILES),
            get(stranger, store, row + FILES + '/' + file), ranged(stranger, store, row + FILES + '/' + file),
            post(stranger, store, row), delete(stranger, store, row + FILES + '/' + file));
        final List<HttpStatus> missingRows = List.of(get(stranger, store, missing + FILES),
            post(stranger, store, missing), delete(stranger, store, missing + FILES + '/' + file));
        final List<StoredFile> lookedUp = lookup(stranger, store, row);
        final List<HttpStatus> owners = List.of(get(owner, store, row + FILES),
            get(owner, store, row + FILES + '/' + file), ranged(owner, store, row + FILES + '/' + file));
        final List<StoredFile> ownLookup = lookup(owner, store, row);
        remove(owner, store, row);

        // Assert
        assertThat(strangers).as("%s: another subject's row answers 404 on every file route", store.collection())
            .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(missingRows).as("%s: exactly what a missing row answers", store.collection())
            .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(lookedUp).as("%s: the lookup lists nothing for a row out of reach", store.collection()).isEmpty();
        assertThat(owners).as("%s: the owner keeps every route", store.collection())
            .containsExactly(HttpStatus.OK, HttpStatus.OK, HttpStatus.PARTIAL_CONTENT);
        assertThat(ownLookup).extracting(StoredFile::id).containsExactly(file);
    }

    private void verifyRefusedWritesLeaveNoTrace(final Store store) {

        // Arrange
        final RestTestClient owner = clientFor(OWNER, USER);
        final RestTestClient stranger = clientFor(STRANGER, USER);
        final UUID row = create(owner, store);
        final UUID file = upload(owner, store, row);

        // Act
        post(stranger, store, row);
        delete(stranger, store, row + FILES + '/' + file);
        final long rows = rowsOf(store, row);
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(owner, store, row);

        // Assert
        assertThat(rows)
            .as("%s: the refused upload stored nothing, the refused removal kept the file", store.collection())
            .isOne();
        assertThat(announced).as("%s: a refused removal announces nothing", store.collection()).isEmpty();
    }

    private void verifySharedRow(final Store store) {

        // Arrange
        final RestTestClient admin = clientFor(ADMINISTRATOR, USER, ADMIN);
        final RestTestClient reader = clientFor(STRANGER, USER);
        final UUID row = create(admin, store);
        final UUID file = upload(admin, store, row);

        // Act
        final List<HttpStatus> reads
            = List.of(get(reader, store, row + FILES), get(reader, store, row + FILES + '/' + file));
        final List<HttpStatus> writes
            = List.of(post(reader, store, row), delete(reader, store, row + FILES + '/' + file));
        final List<AttachmentRemoved> refused = announcedFor(file);
        final HttpStatus removed = delete(admin, store, row + FILES + '/' + file);
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(admin, store, row);

        // Assert
        assertThat(reads).as("%s: a shared row's files are read by every subject", store.collection())
            .containsOnly(HttpStatus.OK);
        assertThat(writes).as("%s: but changed only by an administrator", store.collection())
            .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(refused).isEmpty();
        assertThat(removed).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(announced).singleElement().satisfies(event -> assertThat(event.ownerId()).isEqualTo(row));
    }

    private UUID create(final RestTestClient as, final Store store) {

        final Map<String,
            Object> created = as.post()
                .uri(store.collection())
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"file access probe\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return UUID.fromString(String.valueOf(Objects.requireNonNull(created).get("id")));
    }

    // The rows live in tables other suites read too, so each case removes what it created.
    private static void remove(final RestTestClient as, final Store store, final UUID row) {

        as.delete().uri(store.collection() + '/' + row).exchange().expectStatus().is2xxSuccessful();
    }

    private static UUID upload(final RestTestClient as, final Store store, final UUID row) {

        return Objects.requireNonNull(multipart(as, store, row).expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private static HttpStatus post(final RestTestClient as, final Store store, final UUID row) {

        return statusOf(multipart(as, store, row));
    }

    private static RestTestClient.ResponseSpec multipart(final RestTestClient as, final Store store, final UUID row) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder
            .part("file", new ByteArrayResource(("access probe " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8)))
            .filename(UUID.randomUUID() + ".bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return as.post()
            .uri(store.collection() + '/' + row + FILES)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange();
    }

    private static HttpStatus get(final RestTestClient as, final Store store, final String path) {

        return statusOf(as.get().uri(store.collection() + '/' + path).exchange());
    }

    private static HttpStatus ranged(final RestTestClient as, final Store store, final String path) {

        return statusOf(
            as.get().uri(store.collection() + '/' + path).header(HttpHeaders.RANGE, FIRST_BYTES).exchange());
    }

    private static HttpStatus delete(final RestTestClient as, final Store store, final String path) {

        return statusOf(as.delete().uri(store.collection() + '/' + path).exchange());
    }

    private static HttpStatus statusOf(final RestTestClient.ResponseSpec response) {

        return HttpStatus.valueOf(response.returnResult().getStatus().value());
    }

    private static List<StoredFile> lookup(final RestTestClient as, final Store store, final UUID row) {

        return as.get()
            .uri(store.collection() + FILES + "/by-owners?ownerIds=" + row)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(STORED_FILES)
            .returnResult()
            .getResponseBody();
    }

    private long rowsOf(final Store store, final UUID row) {

        return Objects.requireNonNull(jdbc.queryForObject(
            "SELECT count(*) FROM %s WHERE owner_id = ?".formatted(store.fileTable()), Long.class, row));
    }

    private List<AttachmentRemoved> announcedFor(final UUID file) {

        return log.recent().stream().filter(removed -> removed.file().id().equals(file)).toList();
    }

    private RestTestClient clientFor(final String subject, final String... roles) {

        return client.mutate()
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTestFactory.mintForSubject(subject, roles))
            .build();
    }

    /**
     * One store's attachment.
     *
     * @param collection the entity's collection.
     * @param fileTable  the attachment's file table.
     */
    private record Store(String collection, String fileTable) {

    }
}
