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

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FilesCommand;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileCommand;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for {@code files reconcile} on the reactive stack (R2DBC and the reactive object
 * store): a real upload leaves a real row and a real file, a stray file and a lost file are planted beside them,
 * and the command is run the way an administrator runs it.
 *
 * <p>
 * Proves, against a running reactive server, a real PostgreSQL database read through R2DBC and the local object
 * store, that a dry run lists the stray file and the row whose file is lost and deletes nothing, and that
 * {@code --delete} removes the old stray file only, never the young one an upload in flight would look like and
 * never one a row refers to.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestReconcileFT {

    /** The base path the {@code Manifest} entity is exposed at. */
    private static final String PATH = "/api/manifests";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The bucket the unnamed attachment stores into. */
    private static final String BUCKET = "manifest";

    /** The file table of the unnamed attachment. */
    private static final String FILE_TABLE = "manifest_file";

    /** What the text report says of an orphan it left in place. */
    private static final String REPORTED = "orphan reported ";

    /** The reconcile command word. */
    private static final String RECONCILE = "reconcile";

    /** The option restricting the run to the manifest bucket. */
    private static final String BUCKET_OPTION = "--bucket";

    /** The exit status of a run that found differences. */
    private static final int FINDINGS = 1;

    /** The root of the object store this test boots with: its own, so no other test's files are in it. */
    private static final Path STORE = createStore();

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads and changes the file rows directly. */
    @Autowired
    private DatabaseClient database;

    /** The reconciler the application wired. */
    @Autowired
    private FileReconciler reconciler;

    /** The root of the store, as configured. */
    @Value("${ultima-nexus.file.base-path}")
    private String basePath;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @DynamicPropertySource
    static void configureStore(final DynamicPropertyRegistry registry) {

        registry.add("ultima-nexus.file.base-path", STORE::toString);
    }

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldReportStrayAndLostFilesThenDeleteOnlyTheOldStrayOne() throws IOException {

        // Arrange
        final UUID manifest = createManifest();
        final String keptKey = keyOf(uploadFile(manifest, "kept.txt"));
        final String lostKey = keyOf(uploadFile(manifest, "lost.txt"));
        final String oldStray = stray("old-" + UUID.randomUUID(), Duration.ofDays(3));
        final String inFlight = stray("young-" + UUID.randomUUID(), Duration.ofMinutes(5));
        Files.delete(file(lostKey));

        // Act
        final Run dryRun = run(RECONCILE, BUCKET_OPTION, BUCKET);

        // Assert
        assertThat(dryRun.status()).as("differences remain").isEqualTo(FINDINGS);
        assertThat(dryRun.out()).contains(REPORTED + BUCKET + "/" + oldStray)
            .contains("dangling " + FILE_TABLE)
            .contains(lostKey)
            .doesNotContain(REPORTED + BUCKET + "/" + keptKey);
        assertThat(Files.exists(file(oldStray))).as("a dry run deletes nothing").isTrue();

        // Act
        final Run deleting = run(RECONCILE, "--delete", BUCKET_OPTION, BUCKET, "--format", "json");

        // Assert
        assertThat(deleting.out()).startsWith("{\"dryRun\":false")
            .contains("\"outcome\":\"DELETED\"")
            .contains("\"key\":\"" + oldStray + "\"");
        assertThat(Files.exists(file(oldStray))).as("the old stray file").isFalse();
        assertThat(Files.exists(file(inFlight))).as("a file as young as an upload in flight").isTrue();
        assertThat(Files.exists(file(keptKey))).as("a file a row refers to").isTrue();
        assertThat(fileRows(manifest)).as("no row is touched").isEqualTo(2);
    }

    private Run run(final String... arguments) {

        final StringWriter out = new StringWriter();
        final StringWriter err = new StringWriter();
        final CommandLine.IFactory factory = new CommandLine.IFactory() {

            @Override
            public <K> K create(final Class<K> type) throws Exception {

                if (type == ReconcileCommand.class) {

                    return type.cast(new ReconcileCommand(reconciler));
                }
                return CommandLine.defaultFactory().create(type);
            }
        };
        final CommandLine line = new CommandLine(new FilesCommand(), factory);

        line.setOut(new PrintWriter(out));
        line.setErr(new PrintWriter(err));
        return new Run(line.execute(arguments), out.toString(), err.toString());
    }

    private Path file(final String key) {

        return Path.of(basePath).resolve(BUCKET).resolve(key);
    }

    // A file nobody recorded, written as an interrupted upload would have, and dated as long ago as asked.
    private String stray(final String name, final Duration age) throws IOException {

        final String key = "stray/" + name + ".txt";

        Files.createDirectories(file(key).getParent());
        Files.writeString(file(key), name);
        Files.setLastModifiedTime(file(key), FileTime.from(Instant.now().minus(age)));
        return key;
    }

    private long fileRows(final UUID manifestId) {

        final Long rows = database.sql("SELECT count(*) AS total FROM " + FILE_TABLE + " WHERE owner_id = :owner")
            .bind("owner", manifestId)
            .map(row -> row.get("total", Long.class))
            .one()
            .block();

        return Objects.requireNonNullElse(rows, 0L);
    }

    private String keyOf(final UUID file) {

        return Objects.requireNonNull(database.sql("SELECT storage_key FROM " + FILE_TABLE + " WHERE id = :id")
            .bind("id", file)
            .map(row -> row.get("storage_key", String.class))
            .one()
            .block());
    }

    private UUID createManifest() {

        final ManifestView created = webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-RECONCILE"))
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

    private static Path createStore() {

        try {

            return Files.createTempDirectory("reconcile-ft-store-");
        } catch (final IOException failure) {

            throw new IllegalStateException("Cannot create the object store of the test", failure);
        }
    }

    /**
     * What one run of the command did.
     *
     * @param status the exit status.
     * @param out    standard output.
     * @param err    standard error.
     */
    private record Run(int status, String out, String err) {}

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
