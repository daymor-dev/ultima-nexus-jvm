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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschema;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.DanglingRow;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.Orphan;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileListener;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileOptions;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the files of a schema-isolated entity, over Spring Data JDBC ({@code Manifest}) and jOOQ ({@code Invoice}),
 * live in the tenant's own schema and under the tenant's own key prefix.
 *
 * <p>
 * Both tenants upload the same bytes: each gets a file row and a ledger row in its own schema, an object under its own
 * prefix, and neither upload is deduplicated against the other. The default schema holds none of it. Another tenant
 * naming a row's id gets {@code 404} on its files, and {@code files reconcile} with removal on takes the orphans of
 * both listed tenants, never an object a row records, and only reports an object of a tenant it does not list.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class SchemaFileFT {

    /** The schema of no tenant. */
    private static final String DEFAULT_SCHEMA = "public";

    /** How old an orphan is, past any grace period. */
    private static final Duration ORPHAN_AGE = Duration.ofDays(3);

    /** The first tenant. */
    private static final String ACME = SchemaRequests.ACME;

    /** The other tenant. */
    private static final String GLOBEX = SchemaRequests.GLOBEX;

    /** The files segment of an entity's address. */
    private static final String FILES = "/files";

    /** The bytes both tenants upload. */
    private static final byte[] BYTES = "the same scanned bytes".getBytes(StandardCharsets.UTF_8);

    /** The shortest grace period a reconciliation accepts. */
    private static final Duration SHORT_GRACE = Duration.ofMinutes(1);

    /** The stores whose files are proved. */
    private static final List<Store> STORES
        = List.of(new Store("/api/manifests", "{\"reference\":\"schema file probe\"}", "manifest"),
            new Store("/api/invoices", "{\"number\":\"schema file probe\"}", "invoice"));

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** The database the application writes. */
    @Autowired
    private DataSource dataSource;

    /** Creates and migrates a tenant's schema. */
    @Autowired
    private TenantSchemaProvisioner provisioner;

    /** Reconciles the store with the tables of every tenant's schema. */
    @Autowired
    private FileReconciler reconciler;

    /** The directory the local store writes under. */
    @Value("${ultima-nexus.file.base-path}")
    private Path basePath;

    /** Plain SQL access around the generated code and the routing data source. */
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {

        jdbc = new JdbcTemplate(dataSource);
        STORES.forEach(store -> SchemaRequests.provisionBothTenants(provisioner, jdbc, store.fileTable(),
            store.ledger(), store.getTable()));
    }

    @AfterEach
    void tearDown() {

        STORES.forEach(
            store -> SchemaRequests.emptyBothTenants(jdbc, store.fileTable(), store.ledger(), store.getTable()));
    }

    @Test
    void shouldKeepEachTenantsFileLedgerAndObjectInItsOwnSchemaAndPrefix() {

        STORES.forEach(this::verifyApart);
    }

    @Test
    void shouldAnswerTheFilesOfAnotherTenantsRowAsForTheMissingOne() {

        STORES.forEach(this::verifyOtherTenantGetsNotFound);
    }

    @Test
    void shouldReconcileEachListedTenantsSchemaAndOnlyReportAnUnlistedTenantsObject() throws IOException {

        for (final Store store: STORES) {

            verifyReconciliation(store);
        }
    }

    private void verifyApart(final Store store) {

        // Arrange
        final UUID acmeRow = create(ACME, store);
        final UUID globexRow = create(GLOBEX, store);

        // Act
        final UUID acmeFile = upload(ACME, store, acmeRow);
        final UUID globexFile = upload(GLOBEX, store, globexRow);

        // Assert
        assertThat(keyOf(ACME, store, acmeFile)).as("%s: the first tenant's object", store.getCollection())
            .startsWith("acme/");
        assertThat(keyOf(GLOBEX, store, globexFile)).as("%s: the other tenant's own object", store.getCollection())
            .startsWith("globex/");
        assertThat(rows(ACME, store.fileTable())).isOne();
        assertThat(rows(GLOBEX, store.fileTable())).isOne();
        assertThat(rows(DEFAULT_SCHEMA, store.fileTable()))
            .as("%s: nothing in the default schema", store.getCollection())
            .isZero();
        assertThat(refs(ACME, store)).as("%s: the first tenant's ledger", store.getCollection()).isOne();
        assertThat(refs(GLOBEX, store)).as("%s: not a share of the first tenant's", store.getCollection()).isOne();
        assertThat(rows(DEFAULT_SCHEMA, store.ledger())).isZero();
    }

    private void verifyOtherTenantGetsNotFound(final Store store) {

        // Arrange
        final UUID row = create(ACME, store);
        final UUID file = upload(ACME, store, row);

        // Act
        final HttpStatus listing = statusOf(GLOBEX, store.getCollection() + '/' + row + FILES);
        final HttpStatus download = statusOf(GLOBEX, store.getCollection() + '/' + row + FILES + '/' + file);

        // Assert
        assertThat(listing).as("%s: the listing", store.getCollection()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(download).as("%s: a download", store.getCollection()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(statusOf(ACME, store.getCollection() + '/' + row + FILES + '/' + file)).isEqualTo(HttpStatus.OK);
    }

    private void verifyReconciliation(final Store store) throws IOException {

        // Arrange
        final String acmeKey = keyOf(ACME, store, upload(ACME, store, create(ACME, store)));
        final String globexKey = keyOf(GLOBEX, store, upload(GLOBEX, store, create(GLOBEX, store)));
        final Path acmeOrphan = stale(store, "acme/orphan-" + UUID.randomUUID());
        final Path globexOrphan = stale(store, "globex/orphan-" + UUID.randomUUID());
        final Path unlisted = stale(store, "initech/orphan-" + UUID.randomUUID());
        final List<Orphan> reported = new ArrayList<>();

        // Act
        reconciler.run(new ReconcileOptions(SHORT_GRACE, true, false, Set.of(store.getTable())),
            new ReconcileListener() {

                @Override
                public void orphan(final Orphan orphan) {

                    reported.add(orphan);
                }

                @Override
                public void refused(final String bucket) {

                    // not expected: both tenants record a key
                }

                @Override
                public void dangling(final DanglingRow row) {

                    // not expected
                }
            });

        // Assert
        assertThat(Files.exists(acmeOrphan)).as("%s: the first tenant's orphan is taken", store.getTable()).isFalse();
        assertThat(Files.exists(globexOrphan)).as("%s: the other tenant's orphan is taken", store.getTable()).isFalse();
        assertThat(Files.exists(objectOf(store, acmeKey))).as("a recorded object stays").isTrue();
        assertThat(Files.exists(objectOf(store, globexKey))).as("the other tenant's recorded object stays").isTrue();
        assertThat(Files.exists(unlisted)).as("%s: an unlisted tenant's object is never removed", store.getTable())
            .isTrue();
        assertThat(reported).extracting(Orphan::key)
            .as("%s: the unlisted tenant's object is reported", store.getTable())
            .anyMatch(key -> key.startsWith("initech/"));
    }

    private Path objectOf(final Store store, final String key) {

        return basePath.resolve(store.getTable()).resolve(key);
    }

    // An object no row records, older than the grace period.
    private Path stale(final Store store, final String key) throws IOException {

        final Path object = objectOf(store, key);
        Files.createDirectories(object.getParent());
        Files.writeString(object, "orphan");
        Files.setLastModifiedTime(object, FileTime.from(Instant.now().minus(ORPHAN_AGE)));
        return object;
    }

    private long rows(final String schema, final String table) {

        return Objects.requireNonNull(jdbc.queryForObject("SELECT COUNT(*) FROM " + schema + '.' + table, Long.class));
    }

    private String keyOf(final String tenant, final Store store, final UUID file) {

        return Objects.requireNonNull(jdbc.queryForObject(
            "SELECT storage_key FROM " + tenant + '.' + store.fileTable() + " WHERE id = ?", String.class, file));
    }

    // The single ledger row of the tenant's schema.
    private int refs(final String tenant, final Store store) {

        return Objects
            .requireNonNull(jdbc.queryForObject("SELECT refs FROM " + tenant + '.' + store.ledger(), Integer.class));
    }

    private UUID create(final String tenant, final Store store) {

        return UUID.fromString(String.valueOf(Objects.requireNonNull(client.post()
            .uri(store.getCollection())
            .header(SchemaRequests.TENANT_HEADER, tenant)
            .contentType(MediaType.APPLICATION_JSON)
            .body(store.getBody())
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody(JSON_OBJECT)
            .returnResult()
            .getResponseBody()).get("id")));
    }

    private UUID upload(final String tenant, final Store store, final UUID row) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ByteArrayResource(BYTES))
            .filename("scan.bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return Objects.requireNonNull(client.post()
            .uri(store.getCollection() + '/' + row + FILES)
            .header(SchemaRequests.TENANT_HEADER, tenant)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private HttpStatus statusOf(final String tenant, final String path) {

        return HttpStatus.valueOf(client.get()
            .uri(path)
            .header(SchemaRequests.TENANT_HEADER, tenant)
            .exchange()
            .returnResult()
            .getStatus()
            .value());
    }

    /** One store's attachment. */
    private static final class Store {

        /** The entity's collection. */
        private final String collection;

        /** The body creating a row. */
        private final String body;

        /** The entity's table, which the entity's bucket is named after. */
        private final String table;

        Store(final String collection, final String body, final String table) {

            this.collection = collection;
            this.body = body;
            this.table = table;
        }

        String getCollection() {

            return collection;
        }

        String getBody() {

            return body;
        }

        String getTable() {

            return table;
        }

        String fileTable() {

            return table + "_file";
        }

        String ledger() {

            return table + "_file_blob";
        }
    }
}
