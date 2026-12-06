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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyrelational;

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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, on the servlet stack, on Spring Data JDBC ({@code Manifest}) and jOOQ ({@code Invoice}), that the files of
 * a {@code @TenantScoped} row are served only to the row's tenant.
 *
 * <p>
 * Another tenant naming the row's id gets {@code 404} on every file route (the listing, a download, a byte range, an
 * upload, a removal), exactly what a row that does not exist answers, and the many-owner lookup lists nothing for it;
 * a refused upload stores nothing, a refused removal keeps the file and announces nothing. The row's own tenant keeps
 * every route, and its removal is announced.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.tenancy.resolver=HEADER"
})
@ActiveProfiles("test")
class TenantFileAccessFT {

    /** The header naming the request's tenant. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The tenant owning the rows. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** The files segment of an entity's address. */
    private static final String FILES = "/files";

    /** The first bytes of a file, asked for as a range. */
    private static final String FIRST_BYTES = "bytes=0-3";

    /** The stores whose files are proved. */
    private static final List<Store> STORES
        = List.of(new Store("/api/manifests", "{\"reference\":\"tenant file probe\"}", "manifest_file"),
            new Store("/api/invoices", "{\"number\":\"tenant file probe\"}", "invoice_file"));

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

    /** Reads the file rows directly. */
    @Autowired
    private JdbcTemplate jdbc;

    /** The application's listener on removed files. */
    @Autowired
    private RemovedFileLog log;

    @Test
    void shouldAnswerEveryFileRouteOfAnotherTenantsRowAsForMissingOne() {

        STORES.forEach(this::verifyOtherTenantGetsNotFound);
    }

    @Test
    void shouldStoreAndAnnounceNothingForRefusedWritesOfAnotherTenant() {

        STORES.forEach(this::verifyRefusedWritesLeaveNoTrace);
    }

    @Test
    void shouldLetTheRowsTenantRemoveItsFileAndAnnounceIt() {

        STORES.forEach(this::verifyOwnRemoval);
    }

    private void verifyOtherTenantGetsNotFound(final Store store) {

        // Arrange
        final UUID row = create(store);
        final UUID file = upload(store, row);
        final UUID missing = UUID.randomUUID();

        // Act
        final List<HttpStatus> otherTenant = List.of(get(GLOBEX, store, row + FILES),
            get(GLOBEX, store, row + FILES + '/' + file), ranged(GLOBEX, store, row + FILES + '/' + file),
            post(GLOBEX, store, row), delete(GLOBEX, store, row + FILES + '/' + file));
        final List<HttpStatus> missingRows = List.of(get(GLOBEX, store, missing + FILES), post(GLOBEX, store, missing),
            delete(GLOBEX, store, missing + FILES + '/' + file));
        final List<StoredFile> lookedUp = lookup(GLOBEX, store, row);
        final List<HttpStatus> ownTenant = List.of(get(ACME, store, row + FILES),
            get(ACME, store, row + FILES + '/' + file), ranged(ACME, store, row + FILES + '/' + file));
        final List<StoredFile> ownLookup = lookup(ACME, store, row);
        remove(store, row);

        // Assert
        assertThat(otherTenant).as("%s: another tenant's row answers 404 on every file route", store.collection())
            .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(missingRows).as("%s: exactly what a missing row answers", store.collection())
            .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(lookedUp).as("%s: the lookup lists nothing for another tenant's row", store.collection()).isEmpty();
        assertThat(ownTenant).as("%s: the row's tenant keeps every route", store.collection())
            .containsExactly(HttpStatus.OK, HttpStatus.OK, HttpStatus.PARTIAL_CONTENT);
        assertThat(ownLookup).extracting(StoredFile::id).containsExactly(file);
    }

    private void verifyRefusedWritesLeaveNoTrace(final Store store) {

        // Arrange
        final UUID row = create(store);
        final UUID file = upload(store, row);

        // Act
        post(GLOBEX, store, row);
        delete(GLOBEX, store, row + FILES + '/' + file);
        final long rows = rowsOf(store, row);
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(store, row);

        // Assert
        assertThat(rows)
            .as("%s: the refused upload stored nothing, the refused removal kept the file", store.collection())
            .isOne();
        assertThat(announced).as("%s: a refused removal announces nothing", store.collection()).isEmpty();
    }

    private void verifyOwnRemoval(final Store store) {

        // Arrange
        final UUID row = create(store);
        final UUID file = upload(store, row);

        // Act
        final HttpStatus removed = delete(ACME, store, row + FILES + '/' + file);
        final long rows = rowsOf(store, row);
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(store, row);

        // Assert
        assertThat(removed).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(rows).as("%s: the file row is gone", store.collection()).isZero();
        assertThat(announced).singleElement().satisfies(event -> assertThat(event.ownerId()).isEqualTo(row));
    }

    private UUID create(final Store store) {

        final Map<String,
            Object> created = client.post()
                .uri(store.collection())
                .header(TENANT_HEADER, ACME)
                .contentType(MediaType.APPLICATION_JSON)
                .body(store.body())
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return UUID.fromString(String.valueOf(Objects.requireNonNull(created).get("id")));
    }

    // The rows live in tables other suites read too, so each case removes what it created.
    private void remove(final Store store, final UUID row) {

        client.delete()
            .uri(store.collection() + '/' + row)
            .header(TENANT_HEADER, ACME)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private UUID upload(final Store store, final UUID row) {

        return Objects.requireNonNull(multipart(ACME, store, row).expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private HttpStatus post(final String tenant, final Store store, final UUID row) {

        return statusOf(multipart(tenant, store, row));
    }

    private RestTestClient.ResponseSpec multipart(final String tenant, final Store store, final UUID row) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder
            .part("file", new ByteArrayResource(("tenant probe " + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8)))
            .filename(UUID.randomUUID() + ".bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return client.post()
            .uri(store.collection() + '/' + row + FILES)
            .header(TENANT_HEADER, tenant)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange();
    }

    private HttpStatus get(final String tenant, final Store store, final String path) {

        return statusOf(client.get().uri(store.collection() + '/' + path).header(TENANT_HEADER, tenant).exchange());
    }

    private HttpStatus ranged(final String tenant, final Store store, final String path) {

        return statusOf(client.get()
            .uri(store.collection() + '/' + path)
            .header(TENANT_HEADER, tenant)
            .header(HttpHeaders.RANGE, FIRST_BYTES)
            .exchange());
    }

    private HttpStatus delete(final String tenant, final Store store, final String path) {

        return statusOf(client.delete().uri(store.collection() + '/' + path).header(TENANT_HEADER, tenant).exchange());
    }

    private static HttpStatus statusOf(final RestTestClient.ResponseSpec response) {

        return HttpStatus.valueOf(response.returnResult().getStatus().value());
    }

    private List<StoredFile> lookup(final String tenant, final Store store, final UUID row) {

        return client.get()
            .uri(store.collection() + FILES + "/by-owners?ownerIds=" + row)
            .header(TENANT_HEADER, tenant)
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

    /**
     * One store's attachment.
     *
     * @param collection the entity's collection.
     * @param body       the body creating a row.
     * @param fileTable  the attachment's file table.
     */
    private record Store(String collection, String body, String fileTable) {

    }
}
