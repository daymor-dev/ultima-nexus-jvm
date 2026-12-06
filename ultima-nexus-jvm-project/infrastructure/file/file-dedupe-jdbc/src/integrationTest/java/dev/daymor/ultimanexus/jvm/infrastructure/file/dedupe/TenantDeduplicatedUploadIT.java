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

package dev.daymor.ultimanexus.jvm.infrastructure.file.dedupe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileWrites;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.infrastructure.file.local.LocalFileStorage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving the ledger of a row-level tenant is the tenant's own, against a live PostgreSQL table
 * keyed by tenant and checksum and the local-filesystem object store.
 *
 * <p>
 * Two tenants upload the same bytes: each gets an object under its own key prefix and a ledger row of its own with one
 * reference, neither upload is deduplicated against the other, and releasing one tenant's reference never touches the
 * other's row. One tenant's own repeated uploads still share one object.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@JdbcTest
@Import(TenantDeduplicatedUploadIT.ContainerConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TenantDeduplicatedUploadIT {

    /** The ledger table of the probe attachment. */
    private static final String TABLE = "track_audio_file_blob";

    /** The bucket of the probe attachment. */
    private static final String BUCKET = "track_audio";

    /** The name of the first probe file. */
    private static final String FIRST_FILE = "one.mp3";

    /** The name of the second probe file. */
    private static final String SECOND_FILE = "two.mp3";

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The bytes both tenants upload. */
    private static final byte[] SONG = "the same song".getBytes(StandardCharsets.UTF_8);

    /** The autowired named-parameter operations. */
    @Autowired
    private NamedParameterJdbcOperations jdbc;

    /** The object store the uploads go to. */
    private LocalFileStorage storage;

    /** The directory the object store writes under. */
    private Path root;

    @BeforeEach
    void setUp(@TempDir final Path directory) {

        jdbc.getJdbcOperations().execute("DROP TABLE IF EXISTS " + TABLE);
        jdbc.getJdbcOperations()
            .execute("CREATE TABLE "
                + TABLE
                + " (tenant_id VARCHAR(255) NOT NULL, content_hash VARCHAR NOT NULL, storage_key VARCHAR NOT NULL, "
                + "refs INTEGER NOT NULL, PRIMARY KEY (tenant_id, content_hash))");
        root = directory;
        storage = new LocalFileStorage(directory);
    }

    @Test
    void shouldGiveEachTenantItsOwnObjectAndLedgerRowForTheSameBytes() throws IOException {

        final StoredContent acme = upload(ACME, FIRST_FILE);
        final StoredContent globex = upload(GLOBEX, SECOND_FILE);

        assertThat(acme.checksum()).isEqualTo(globex.checksum());
        assertThat(acme.key()).startsWith("acme/");
        assertThat(globex.key()).startsWith("globex/").isNotEqualTo(acme.key());
        assertThat(objects()).as("one object per tenant").hasSize(2);
        assertThat(references(ACME, acme.checksum())).isOne();
        assertThat(references(GLOBEX, globex.checksum())).isOne();
    }

    @Test
    void shouldShareOneObjectBetweenTheUploadsOfOneTenantOnly() throws IOException {

        final StoredContent first = upload(ACME, FIRST_FILE);
        final StoredContent second = upload(ACME, SECOND_FILE);
        final StoredContent other = upload(GLOBEX, "three.mp3");

        assertThat(second.key()).isEqualTo(first.key());
        assertThat(objects()).hasSize(2);
        assertThat(references(ACME, first.checksum())).isEqualTo(2);
        assertThat(references(GLOBEX, other.checksum())).isOne();
    }

    @Test
    void shouldReleaseOneTenantsReferenceWithoutTouchingTheOthersRow() {

        final StoredContent acme = upload(ACME, FIRST_FILE);
        final StoredContent globex = upload(GLOBEX, SECOND_FILE);

        final boolean released = ledger(ACME).release(acme.checksum());

        assertThat(released).as("the first tenant's last reference").isTrue();
        assertThat(rows(ACME)).isZero();
        assertThat(references(GLOBEX, globex.checksum())).isOne();
    }

    private JdbcContentBlobs ledger(final String tenant) {

        return JdbcContentBlobs.rowLevel(jdbc, TABLE, () -> tenant);
    }

    private StoredContent upload(final String tenant, final String filename) {

        return new FileWrites(tenant).storeDeduplicated(storage, BUCKET,
            UploadedFile.ofBytes(filename, "audio/mpeg", SONG), ledger(tenant));
    }

    private int references(final String tenant, final String checksum) {

        return jdbc.getJdbcOperations()
            .queryForObject("SELECT refs FROM " + TABLE + " WHERE tenant_id = ? AND content_hash = ?", Integer.class,
                tenant, checksum);
    }

    private long rows(final String tenant) {

        return jdbc.getJdbcOperations()
            .queryForObject("SELECT count(*) FROM " + TABLE + " WHERE tenant_id = ?", Long.class, tenant);
    }

    private List<Path> objects() throws IOException {

        try (Stream<Path> files = Files.walk(root)) {

            return files.filter(Files::isRegularFile).toList();
        }
    }

    /** The PostgreSQL the ledger runs against. */
    @Configuration(proxyBeanMethods = false)
    static class ContainerConfig {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {

            return new PostgreSQLContainer("postgres:18-alpine");
        }
    }
}
