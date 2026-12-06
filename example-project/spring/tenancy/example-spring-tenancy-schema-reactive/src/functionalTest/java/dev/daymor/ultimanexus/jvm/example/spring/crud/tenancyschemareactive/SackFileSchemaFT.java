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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemareactive;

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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.DanglingRow;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.Orphan;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileListener;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileOptions;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the files of a schema-isolated entity over R2DBC ({@code Sack}) live in the tenant's own schema and under
 * the tenant's own key prefix, on the reactive stack.
 *
 * <p>
 * Both tenants upload the same bytes: each gets a file row in its own schema and an object under its own prefix, and
 * the default schema holds none of it. Another tenant naming a sack's id gets {@code 404} on its files, and
 * {@code files reconcile} with removal on takes the orphans of both listed tenants, never an object a row records, and
 * only reports an object of a tenant it does not list.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ReactiveStack.WEB_APPLICATION_TYPE)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class SackFileSchemaFT {

    /** The header the tenant runtime resolves the tenant from. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The generated sack collection. */
    private static final String SACKS = "/api/sacks";

    /** The files segment of an entity's address. */
    private static final String FILES = "/files";

    /** The table of sacks, in every tenant's schema. */
    private static final String SACK_TABLE = "sack";

    /** The bucket the objects are stored in, named after the entity. */
    private static final String BUCKET = SACK_TABLE;

    /** The table recording each file, in every tenant's schema. */
    private static final String FILE_TABLE = "sack_file";

    /** The table recording each blob shared by files, in every tenant's schema. */
    private static final String BLOB_TABLE = "sack_file_blob";

    /** The start of a statement counting the rows of a table. */
    private static final String COUNT_FROM = "SELECT COUNT(*) FROM ";

    /** Every table a test run empties, in every tenant's schema, children first. */
    private static final List<String> TABLES = List.of(FILE_TABLE, BLOB_TABLE, SACK_TABLE);

    /** The schema of no tenant. */
    private static final String DEFAULT_SCHEMA = "public";

    /** Why the default schema holds no row. */
    private static final String NOTHING_IN_DEFAULT = "nothing in the default schema";

    /** What every key of a tenant the reconciliation does not list starts with. */
    private static final String UNLISTED_PREFIX = "initech/";

    /** What every key of the first tenant starts with. */
    private static final String ACME_PREFIX = "acme/";

    /** What every key of the other tenant starts with. */
    private static final String GLOBEX_PREFIX = "globex/";

    /** The bytes both tenants upload. */
    private static final byte[] BYTES = "the same delivery note".getBytes(StandardCharsets.UTF_8);

    /** How old an orphan is, past any grace period. */
    private static final Duration ORPHAN_AGE = Duration.ofDays(3);

    /** The shortest grace period a reconciliation accepts. */
    private static final Duration SHORT_GRACE = Duration.ofMinutes(1);

    /** The JSON object a created row answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Creates and migrates a tenant's schema. */
    @Autowired
    private TenantSchemaProvisioner provisioner;

    /** Reads the file rows of every schema, around the generated code. */
    @Autowired
    private DatabaseClient database;

    /** Reconciles the store with the tables of every tenant's schema. */
    @Autowired
    private FileReconciler reconciler;

    /** The directory the local store writes under. */
    @Value("${ultima-nexus.file.base-path}")
    private Path basePath;

    /** Reaches the running application. */
    private WebTestClient client;

    @BeforeEach
    void setUp() {

        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        provisioner.provision(ACME);
        provisioner.provision(GLOBEX);

        empty();
    }

    @AfterEach
    void tearDown() {

        empty();
    }

    private void empty() {

        for (final String tenant: new String[] {
            ACME, GLOBEX
        }) {

            for (final String table: TABLES) {

                database.sql("DELETE FROM " + tenant + '.' + table).fetch().rowsUpdated().block();
            }
        }
    }

    @Test
    void shouldKeepEachTenantsFileRowAndObjectInItsOwnSchemaAndPrefix() {

        // Arrange
        final String acmeSack = create(ACME);
        final String globexSack = create(GLOBEX);

        // Act
        final String acmeFile = upload(ACME, acmeSack);
        final String globexFile = upload(GLOBEX, globexSack);

        // Assert
        assertThat(keyOf(ACME, acmeFile)).startsWith(ACME_PREFIX);
        assertThat(keyOf(GLOBEX, globexFile)).startsWith(GLOBEX_PREFIX);
        assertThat(rows(ACME)).isOne();
        assertThat(rows(GLOBEX)).isOne();
        assertThat(rows(DEFAULT_SCHEMA)).as(NOTHING_IN_DEFAULT).isZero();
    }

    @Test
    void shouldKeepEachTenantsLedgerOfSharedObjectsInItsOwnSchema() {

        // Arrange
        final String acmeFile = upload(ACME, create(ACME));
        final String globexFile = upload(GLOBEX, create(GLOBEX));
        final String acmeSecond = upload(ACME, create(ACME));

        // Assert
        assertThat(ledgerRows(ACME)).as("one object however many notes share it").isOne();
        assertThat(ledgerRows(GLOBEX)).isOne();
        assertThat(ledgerRows(DEFAULT_SCHEMA)).as(NOTHING_IN_DEFAULT).isZero();
        assertThat(keyOf(ACME, acmeSecond)).isEqualTo(keyOf(ACME, acmeFile));
        assertThat(keyOf(GLOBEX, globexFile)).startsWith(GLOBEX_PREFIX).isNotEqualTo(keyOf(ACME, acmeFile));
        assertThat(refs(ACME)).isEqualTo(2);
        assertThat(refs(GLOBEX)).as("not a share of the other tenant's").isOne();
    }

    @Test
    void shouldAnswerTheFilesOfAnotherTenantsSackAsForNoSuchOne() {

        // Arrange
        final String sack = create(ACME);
        final String file = upload(ACME, sack);

        // Act, Assert
        statusOf(GLOBEX, SACKS + '/' + sack + FILES).expectStatus().isNotFound();
        statusOf(GLOBEX, SACKS + '/' + sack + FILES + '/' + file).expectStatus().isNotFound();
        statusOf(ACME, SACKS + '/' + sack + FILES + '/' + file).expectStatus().isOk();
    }

    @Test
    void shouldReconcileEachListedTenantsSchemaAndOnlyReportAnUnlistedTenantsObject() throws IOException {

        // Arrange
        final String acmeKey = keyOf(ACME, upload(ACME, create(ACME)));
        final String globexKey = keyOf(GLOBEX, upload(GLOBEX, create(GLOBEX)));
        final Path acmeOrphan = plantOrphan(ACME_PREFIX);
        final Path globexOrphan = plantOrphan(GLOBEX_PREFIX);
        final Path unlisted = plantOrphan(UNLISTED_PREFIX);
        final List<Orphan> reported = new ArrayList<>();

        // Act
        reconciler.run(new ReconcileOptions(SHORT_GRACE, true, false, Set.of(BUCKET)), new ReconcileListener() {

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
        assertThat(Files.exists(acmeOrphan)).as("the first tenant's orphan is taken").isFalse();
        assertThat(Files.exists(globexOrphan)).as("the other tenant's orphan is taken").isFalse();
        assertThat(Files.exists(basePath.resolve(BUCKET).resolve(acmeKey))).as("a recorded object stays").isTrue();
        assertThat(Files.exists(basePath.resolve(BUCKET).resolve(globexKey))).as("the other's recorded object stays")
            .isTrue();
        assertThat(Files.exists(unlisted)).as("an unlisted tenant's object is never removed").isTrue();
        assertThat(reported).extracting(Orphan::key).anyMatch(key -> key.startsWith(UNLISTED_PREFIX));
    }

    // An object no row records, older than the grace period.
    private Path plantOrphan(final String prefix) throws IOException {

        final Path object = basePath.resolve(BUCKET).resolve(prefix + "orphan-" + UUID.randomUUID());
        Files.createDirectories(object.getParent());
        Files.writeString(object, "orphan");
        Files.setLastModifiedTime(object, FileTime.from(Instant.now().minus(ORPHAN_AGE)));
        return object;
    }

    private long ledgerRows(final String schema) {

        return Objects.requireNonNull(
            database.sql(COUNT_FROM + schema + '.' + BLOB_TABLE).map(row -> row.get(0, Long.class)).one().block());
    }

    private int refs(final String schema) {

        return Objects.requireNonNull(database.sql("SELECT refs FROM " + schema + '.' + BLOB_TABLE)
            .map(row -> row.get(0, Integer.class))
            .one()
            .block());
    }

    private long rows(final String schema) {

        return Objects.requireNonNull(
            database.sql(COUNT_FROM + schema + '.' + FILE_TABLE).map(row -> row.get(0, Long.class)).one().block());
    }

    private String keyOf(final String tenant, final String file) {

        return Objects.requireNonNull(
            database.sql("SELECT storage_key FROM " + tenant + '.' + FILE_TABLE + " WHERE id = CAST(:id AS uuid)")
                .bind("id", file)
                .map(row -> row.get(0, String.class))
                .one()
                .block());
    }

    private String create(final String tenant) {

        final Map<String,
            Object> created = client.post()
                .uri(SACKS)
                .header(TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"label\":\"S-17\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(created, "a created row answers its representation").get("id"));
    }

    private String upload(final String tenant, final String sack) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ByteArrayResource(BYTES))
            .filename("note.bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);

        return Objects.requireNonNull(client.post()
            .uri(SACKS + '/' + sack + FILES)
            .header(TENANT_HEADER, tenant)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody()).replace("\"", "");
    }

    private WebTestClient.ResponseSpec statusOf(final String tenant, final String path) {

        return client.get().uri(path).header(TENANT_HEADER, tenant).exchange();
    }
}
