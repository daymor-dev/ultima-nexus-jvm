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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FilesCommand;
import dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.ReconcileCommand;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for {@code files reconcile}: real uploads leave real rows and real files, stray files
 * and a lost file are planted beside them, and the command is run the way an administrator runs it.
 *
 * <p>
 * Proves, against a running server, a real PostgreSQL database and the local object store, that a dry run lists the
 * stray files and the row whose file is lost while deleting nothing, that {@code --delete} removes the old stray
 * files only (not the young one an upload in flight would look like, not one a row refers to), and that the exit
 * status tells a script which of these happened.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class RecordingReconcileFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** The audio attachment's segment, with the slash that opens it. */
    private static final String AUDIO = "/audio";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The bucket the audio attachment stores into. */
    private static final String BUCKET = "recording_audio";

    /** The audio attachment's file table. */
    private static final String FILE_TABLE = "recording_audio_file";

    /** The audio media type the uploads declare. */
    private static final MediaType AUDIO_TYPE = MediaType.valueOf("audio/mpeg");

    /** What the text report says of an orphan it left in place. */
    private static final String REPORTED = "orphan reported ";

    /** What the text report says of an orphan it removed. */
    private static final String DELETED = "orphan deleted ";

    /** The name of the upload a row refers to. */
    private static final String KEPT = "kept";

    /** The extension of every audio file of the test. */
    private static final String EXTENSION = ".mp3";

    /** The report format asked for as JSON. */
    private static final String JSON = "json";

    /** The option naming the report format. */
    private static final String FORMAT_OPTION = "--format";

    /** The option naming the grace period. */
    private static final String GRACE_OPTION = "--grace-period";

    /** A grace period shorter than the age of the stray file the test plants. */
    private static final String SHORT_GRACE = "PT10M";

    /** The reconcile command word. */
    private static final String RECONCILE = "reconcile";

    /** The option removing orphans. */
    private static final String DELETE = "--delete";

    /** The option restricting the run to the audio bucket. */
    private static final String BUCKET_OPTION = "--bucket";

    /** The exit status of a run that found differences. */
    private static final int FINDINGS = 1;

    /** The root of the object store this test boots with: its own, so no other test's files are in it. */
    private static final Path STORE = createStore();

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Reads the file table directly. */
    @Autowired
    private JdbcTemplate jdbc;

    /** The object store the application writes to. */
    @Autowired
    private FileStoragePort storage;

    /** The reconciler the application wired. */
    @Autowired
    private FileReconciler reconciler;

    /** The root of the store, as configured. */
    @Value("${ultima-nexus.file.base-path}")
    private String basePath;

    @DynamicPropertySource
    static void configureStore(final DynamicPropertyRegistry registry) {

        registry.add("ultima-nexus.file.base-path", STORE::toString);
    }

    @Test
    void shouldReportStrayFilesAndLostFilesAndDeleteNothingByDefault() throws IOException {

        // Arrange
        final UUID recording = createRecording();
        final String keptKey = upload(recording, KEPT);
        final String lostKey = upload(recording, "lost");
        final String strayKey = stray("stray-" + UUID.randomUUID(), Duration.ofDays(3));
        storage.delete(new FileRef(BUCKET, lostKey));

        // Act
        final Run run = run(RECONCILE, BUCKET_OPTION, BUCKET);

        // Assert
        assertThat(run.status()).as("differences remain").isEqualTo(FINDINGS);
        assertThat(run.out()).contains(REPORTED + BUCKET + "/" + strayKey)
            .contains("dangling " + FILE_TABLE)
            .contains(lostKey)
            .doesNotContain(REPORTED + BUCKET + "/" + keptKey);
        assertThat(exists(strayKey)).as("a dry run deletes nothing").isTrue();
        assertThat(exists(keptKey)).as("a referenced file").isTrue();
    }

    @Test
    void shouldDeleteOnlyTheOldStrayFilesWhenAsked() throws IOException {

        // Arrange
        final UUID recording = createRecording();
        final String keptKey = upload(recording, KEPT);
        final String oldStray = stray("old-" + UUID.randomUUID(), Duration.ofDays(3));
        final String inFlight = stray("young-" + UUID.randomUUID(), Duration.ofMinutes(5));

        // Act
        final Run first = run(RECONCILE, DELETE, BUCKET_OPTION, BUCKET);
        final Run second = run(RECONCILE, DELETE, BUCKET_OPTION, BUCKET);

        // Assert
        assertThat(first.out()).contains(DELETED + BUCKET + "/" + oldStray);
        assertThat(exists(oldStray)).as("the old stray file").isFalse();
        assertThat(exists(inFlight)).as("a file as young as an upload in flight").isTrue();
        assertThat(exists(keptKey)).as("a file a row refers to").isTrue();
        assertThat(second.out()).as("nothing left to delete").doesNotContain("orphan deleted");
        assertThat(rows(recording)).as("no row is touched").isOne();
    }

    @Test
    void shouldHonourShorterGracePeriodsAndReportInJson() throws IOException {

        // Arrange
        final String recent = stray("recent-" + UUID.randomUUID(), Duration.ofMinutes(30));

        // Act
        final Run inDay = run(RECONCILE, FORMAT_OPTION, JSON, BUCKET_OPTION, BUCKET);
        final Run json = run(RECONCILE, FORMAT_OPTION, JSON, GRACE_OPTION, SHORT_GRACE, BUCKET_OPTION, BUCKET);
        final Run removed = run(RECONCILE, DELETE, GRACE_OPTION, SHORT_GRACE, BUCKET_OPTION, BUCKET);

        // Assert
        assertThat(inDay.out()).as("younger than the default grace period").doesNotContain(recent);
        assertThat(json.out()).startsWith("{\"dryRun\":true").contains("\"key\":\"" + recent + "\"");
        assertThat(removed.out()).contains(DELETED + BUCKET + "/" + recent);
        assertThat(exists(recent)).isFalse();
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

    // A file nobody recorded, written as an interrupted upload would have, and dated as long ago as asked.
    private String stray(final String name, final Duration age) throws IOException {

        final String key = "stray/" + name + EXTENSION;

        storage.store(FileStorageRequest.of(BUCKET, key, AUDIO_TYPE.toString(),
            new ByteArrayInputStream(name.getBytes(StandardCharsets.UTF_8))));
        Files.setLastModifiedTime(Path.of(basePath).resolve(BUCKET).resolve(key),
            FileTime.from(Instant.now().minus(age)));
        return key;
    }

    private boolean exists(final String key) {

        return Files.isRegularFile(Path.of(basePath).resolve(BUCKET).resolve(key));
    }

    private long rows(final UUID recording) {

        return Objects.requireNonNull(
            jdbc.queryForObject("SELECT count(*) FROM " + FILE_TABLE + " WHERE owner_id = ?", Long.class, recording));
    }

    private String upload(final UUID recording, final String name) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new ByteArrayResource((name + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8)))
            .filename(name + EXTENSION)
            .contentType(AUDIO_TYPE);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();
        final UUID file = Objects.requireNonNull(client.post()
            .uri(COLLECTION + "/" + recording + AUDIO)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());

        return Objects.requireNonNull(
            jdbc.queryForObject("SELECT storage_key FROM " + FILE_TABLE + " WHERE id = ?", String.class, file));
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Reconcile story"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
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
}
