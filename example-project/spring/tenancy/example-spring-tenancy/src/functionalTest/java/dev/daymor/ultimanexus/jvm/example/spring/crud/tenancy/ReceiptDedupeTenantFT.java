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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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

import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.DanglingRow;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.Orphan;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileListener;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileOptions;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileSummary;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, on JPA ({@code Receipt}, Hibernate's {@code @TenantId} discriminator), that a deduplicated attachment of a
 * {@code @TenantScoped} row is the tenant's own: two tenants
 * uploading the same bytes each get an object under their own key prefix and a ledger row of their own, neither
 * upload is deduplicated against the other, and nothing one tenant does reaches the other's file.
 *
 * <p>
 * The assertions read the file rows and the ledger with plain SQL, around the generated service, so what was stored
 * and counted does not rest on the code under test. The reconciliation, run with removal on, takes the orphans of both
 * tenants and never an object a row of either records.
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
class ReceiptDedupeTenantFT {

    /** The header naming the request's tenant. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The tenant owning the first rows. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The collection route of the entity. */
    private static final String COLLECTION = "/api/receipts";

    /** The body creating a row. */
    private static final String BODY = "{\"title\":\"dedupe probe\"}";

    /** The files segment of an entity's address. */
    private static final String FILES = "/files";

    /** The table recording each file. */
    private static final String FILE_TABLE = "receipt_file";

    /** The ledger of the shared objects. */
    private static final String LEDGER = "receipt_file_blob";

    /** The bucket the objects are stored in. */
    private static final String BUCKET = "receipt";

    /** The bytes both tenants upload. */
    private static final byte[] BYTES = "the same scanned bytes".getBytes(StandardCharsets.UTF_8);

    /** How old an orphan is, past any grace period. */
    private static final Duration ORPHAN_AGE = Duration.ofDays(3);

    /** What every key of the first tenant starts with. */
    private static final String ACME_PREFIX = "acme/";

    /** What every key of the other tenant starts with. */
    private static final String GLOBEX_PREFIX = "globex/";

    /** The shortest grace period a reconciliation accepts. */
    private static final Duration SHORT_GRACE = Duration.ofMinutes(1);

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Reads the file rows and the ledger directly. */
    @Autowired
    private JdbcTemplate jdbc;

    /** Reconciles the store with the tables. */
    @Autowired
    private FileReconciler reconciler;

    /** The directory the local store writes under. */
    @Value("${ultima-nexus.file.base-path}")
    private Path basePath;

    @Test
    void shouldKeepEachTenantsObjectAndLedgerRowApartWhenBothUploadTheSameBytes() {

        // Arrange
        final UUID acmeRow = create(ACME);
        final UUID globexRow = create(GLOBEX);

        // Act
        final UUID acmeFile = upload(ACME, acmeRow);
        final UUID globexFile = upload(GLOBEX, globexRow);
        final String acmeKey = keyOf(acmeFile);
        final String globexKey = keyOf(globexFile);

        // Assert
        assertThat(acmeKey).startsWith(ACME_PREFIX);
        assertThat(globexKey).startsWith(GLOBEX_PREFIX).isNotEqualTo(acmeKey);
        assertThat(refsOf(ACME, acmeFile)).as("the first tenant's ledger row").isOne();
        assertThat(refsOf(GLOBEX, globexFile)).as("the other tenant's own ledger row, not a share of the first")
            .isOne();
        assertThat(storageKeyOf(ACME, acmeFile)).isEqualTo(acmeKey);
        assertThat(storageKeyOf(GLOBEX, globexFile)).isEqualTo(globexKey);

        // Clean up
        remove(ACME, acmeRow);
        remove(GLOBEX, globexRow);
    }

    @Test
    void shouldShareOneObjectOnlyInsideOneTenant() {

        // Arrange
        final UUID first = create(ACME);
        final UUID second = create(ACME);
        final UUID other = create(GLOBEX);
        final UUID otherFile = upload(GLOBEX, other);

        // Act
        final UUID firstFile = upload(ACME, first);
        final UUID secondFile = upload(ACME, second);

        // Assert
        assertThat(keyOf(secondFile)).as("the same tenant's identical upload shares the object")
            .isEqualTo(keyOf(firstFile));
        assertThat(refsOf(ACME, firstFile)).isEqualTo(2);
        assertThat(refsOf(GLOBEX, otherFile)).as("the other tenant's count never moved").isOne();
        assertThat(keyOf(otherFile)).startsWith(GLOBEX_PREFIX).isNotEqualTo(keyOf(firstFile));

        // Clean up
        remove(ACME, first);
        remove(ACME, second);
        remove(GLOBEX, other);
    }

    @Test
    void shouldLetTenantRemoveItsFilesWithoutTouchingTheOthersObject() {

        // Arrange
        final UUID acmeRow = create(ACME);
        final UUID globexRow = create(GLOBEX);
        final UUID acmeFile = upload(ACME, acmeRow);
        final UUID globexFile = upload(GLOBEX, globexRow);
        final String globexKey = keyOf(globexFile);

        // Act
        final HttpStatus removed = delete(ACME, acmeRow + FILES + '/' + acmeFile);

        // Assert
        assertThat(removed).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(Files.exists(objectOf(globexKey))).as("the other tenant's object is still stored").isTrue();
        assertThat(refsOf(GLOBEX, globexFile)).isOne();
        assertThat(download(GLOBEX, globexRow, globexFile)).isEqualTo(BYTES);
        assertThat(statusOf(ACME, acmeRow + FILES + '/' + globexFile)).isEqualTo(HttpStatus.NOT_FOUND);

        // Clean up
        remove(ACME, acmeRow);
        remove(GLOBEX, globexRow);
    }

    @Test
    void shouldReconcileTheOrphansOfBothTenantsAndNeverAnObjectRowsRecord() throws IOException {

        // Arrange
        final UUID acmeRow = create(ACME);
        final UUID globexRow = create(GLOBEX);
        final String acmeKey = keyOf(upload(ACME, acmeRow));
        final String globexKey = keyOf(upload(GLOBEX, globexRow));
        final Path acmeOrphan = plantOrphan(ACME_PREFIX);
        final Path globexOrphan = plantOrphan(GLOBEX_PREFIX);

        // Act
        final ReconcileSummary summary
            = reconciler.run(new ReconcileOptions(SHORT_GRACE, true, false, Set.of(BUCKET)), new QuietListener());

        // Assert
        assertThat(summary.orphans().deleted()).isGreaterThanOrEqualTo(2);
        assertThat(Files.exists(acmeOrphan)).as("the first tenant's orphan is taken").isFalse();
        assertThat(Files.exists(globexOrphan)).as("the other tenant's orphan is taken").isFalse();
        assertThat(Files.exists(objectOf(acmeKey))).as("a recorded object stays").isTrue();
        assertThat(Files.exists(objectOf(globexKey))).as("the other tenant's recorded object stays").isTrue();

        // Clean up
        remove(ACME, acmeRow);
        remove(GLOBEX, globexRow);
    }

    private Path objectOf(final String key) {

        return basePath.resolve(BUCKET).resolve(key);
    }

    // An object no row records, older than the grace period.
    private Path plantOrphan(final String prefix) throws IOException {

        final Path object = objectOf(prefix + "orphan-" + UUID.randomUUID());
        Files.createDirectories(object.getParent());
        Files.writeString(object, "orphan");
        Files.setLastModifiedTime(object, FileTime.from(Instant.now().minus(ORPHAN_AGE)));
        return object;
    }

    private String keyOf(final UUID file) {

        return Objects.requireNonNull(
            jdbc.queryForObject("SELECT storage_key FROM " + FILE_TABLE + " WHERE id = ?", String.class, file));
    }

    // The ledger row of the tenant for the content the file holds.
    private int refsOf(final String tenant, final UUID file) {

        return Objects.requireNonNull(ledgerColumn("refs", Integer.class, tenant, file));
    }

    private String storageKeyOf(final String tenant, final UUID file) {

        return Objects.requireNonNull(ledgerColumn("storage_key", String.class, tenant, file));
    }

    private <T> T ledgerColumn(final String column, final Class<T> type, final String tenant, final UUID file) {

        return jdbc.queryForObject("SELECT "
            + column
            + " FROM "
            + LEDGER
            + " WHERE tenant_id = ? AND content_hash = (SELECT content_hash FROM "
            + FILE_TABLE
            + " WHERE id = ?)", type, tenant, file);
    }

    private UUID create(final String tenant) {

        final Map<String,
            Object> created = client.post()
                .uri(COLLECTION)
                .header(TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .body(BODY)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return UUID.fromString(String.valueOf(Objects.requireNonNull(created).get("id")));
    }

    // The rows live in tables other suites read too, so each case removes what it created.
    private void remove(final String tenant, final UUID row) {

        client.delete()
            .uri(COLLECTION + '/' + row)
            .header(TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private UUID upload(final String tenant, final UUID row) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ByteArrayResource(BYTES))
            .filename("scan.bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return Objects.requireNonNull(client.post()
            .uri(COLLECTION + '/' + row + FILES)
            .header(TENANT_HEADER, tenant)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private HttpStatus delete(final String tenant, final String path) {

        return HttpStatus.valueOf(client.delete()
            .uri(COLLECTION + '/' + path)
            .header(TENANT_HEADER, tenant)
            .exchange()
            .returnResult()
            .getStatus()
            .value());
    }

    private HttpStatus statusOf(final String tenant, final String path) {

        return HttpStatus.valueOf(client.get()
            .uri(COLLECTION + '/' + path)
            .header(TENANT_HEADER, tenant)
            .exchange()
            .returnResult()
            .getStatus()
            .value());
    }

    private byte[] download(final String tenant, final UUID row, final UUID file) {

        return client.get()
            .uri(COLLECTION + '/' + row + FILES + '/' + file)
            .header(TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();
    }

    /** A listener that ignores what the reconciliation finds; the summary carries the totals. */
    private static final class QuietListener implements ReconcileListener {

        @Override
        public void orphan(final Orphan orphan) {

            // totals only
        }

        @Override
        public void refused(final String bucket) {

            // totals only
        }

        @Override
        public void dangling(final DanglingRow row) {

            // totals only
        }
    }
}
