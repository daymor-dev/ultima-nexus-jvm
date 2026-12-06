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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the reactive {@code @StoreFile} attachment
 * stack, exercising the generated non-blocking WebFlux file sub-resource
 * controller — multipart upload, streamed download, delete — against a real
 * PostgreSQL database through {@link WebTestClient} bound to a running reactive
 * server.
 *
 * <p>
 * Uploads a file to a {@code Manifest}, downloads it and asserts the bytes and
 * filename round-trip, then deletes it and asserts the download 404s — proving
 * the reactive file path streams end to end without a servlet or JPA in sight.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestFileFT {

    /** The base path the {@code Manifest} entity is exposed at. */
    private static final String PATH = "/api/manifests";

    /** The files sub-resource path segment. */
    private static final String FILES = "/files";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** Twice the declared 1KB ceiling, so the refusal is unambiguous. */
    private static final int OVERSIZED_BYTES = 2048;

    /** The uploaded file's name. */
    private static final String FILENAME = "manifest.txt";

    /** A second attachment's name, so a listing has two rows to tell apart. */
    private static final String SECOND_FILENAME = "customs.txt";

    /** The uploaded file's bytes. */
    private static final byte[] CONTENT = "reactive-attachment-payload".getBytes(StandardCharsets.UTF_8);

    /** The 415 status an upload of an undeclared content type answers with. */
    private static final int UNSUPPORTED_MEDIA_TYPE = HttpStatus.UNSUPPORTED_MEDIA_TYPE.value();

    /** The 413 status an upload past the declared ceiling answers with. */
    private static final int CONTENT_TOO_LARGE = HttpStatus.CONTENT_TOO_LARGE.value();

    /** The 404 status the download returns once the file is gone. */
    private static final int NOT_FOUND = HttpStatus.NOT_FOUND.value();

    /** The status a ranged download answers with. */
    private static final int PARTIAL_CONTENT = HttpStatus.PARTIAL_CONTENT.value();

    /** The status a range outside the object is refused with. */
    private static final int RANGE_NOT_SATISFIABLE = HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE.value();

    /** The number of leading bytes the ranged download asks for. */
    private static final int PREFIX_LENGTH = 4;

    /** The bucket the unnamed attachment stores into, which is also the stem of its file table. */
    private static final String BUCKET = "manifest";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads the file row the object key is recorded on. */
    @Autowired
    private DatabaseClient database;

    /** The object store the application writes to. */
    @Autowired
    private ReactiveFileStoragePort storage;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldServeRequestedBytesWhenRangeRequestedOnReactiveStack() {

        final UUID manifestId = createManifest();
        final UUID fileId = uploadFile(manifestId);
        final String fileUri = filePath(manifestId, fileId);

        final EntityExchangeResult<byte[]> partial = webTestClient.get()
            .uri(fileUri)
            .header(HttpHeaders.RANGE, "bytes=0-" + (PREFIX_LENGTH - 1))
            .exchange()
            .expectStatus()
            .isEqualTo(PARTIAL_CONTENT)
            .expectBody(byte[].class)
            .returnResult();

        assertThat(partial.getResponseBody()).isEqualTo(Arrays.copyOf(CONTENT, PREFIX_LENGTH));
        assertThat(partial.getResponseHeaders().getFirst(HttpHeaders.CONTENT_RANGE))
            .isEqualTo("bytes 0-" + (PREFIX_LENGTH - 1) + '/' + CONTENT.length);

        // RFC 9110 requires the refusal to name the object's real length so the client can retry
        // with a range that fits; a bare 416 leaves it guessing.
        webTestClient.get()
            .uri(fileUri)
            .header(HttpHeaders.RANGE, "bytes=9000-9999")
            .exchange()
            .expectStatus()
            .isEqualTo(RANGE_NOT_SATISFIABLE)
            .expectHeader()
            .valueEquals(HttpHeaders.CONTENT_RANGE, "bytes */" + CONTENT.length);

        webTestClient.delete().uri(fileUri).exchange().expectStatus().isNoContent();
        // Same shared-context reason as the round-trip test below: the manifest must not outlive
        // this method, or it shifts the generated pagination suite's row counts.
        webTestClient.delete().uri(PATH + "/" + manifestId).exchange().expectStatus().isNoContent();
    }

    @Test
    void shouldUploadDownloadThenDeleteFileWhenManifestOwnsIt() {

        final UUID manifestId = createManifest();
        final UUID fileId = uploadFile(manifestId);

        assertThat(fileId).isNotNull();

        final String fileUri = filePath(manifestId, fileId);

        final byte[] downloaded = webTestClient.get()
            .uri(fileUri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueMatches(HttpHeaders.CONTENT_DISPOSITION, ".*" + FILENAME + ".*")
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();

        assertThat(downloaded).isEqualTo(CONTENT);

        webTestClient.delete().uri(fileUri).exchange().expectStatus().isNoContent();

        webTestClient.get().uri(fileUri).exchange().expectStatus().isEqualTo(NOT_FOUND);

        // The manifest this test created lives in the same table the generated
        // ManifestFT paginates over, and both classes share one application
        // context and database. Leaving it behind shifts every row-count and
        // cursor-boundary assertion in that suite, which fails as an unrelated
        // pagination bug rather than as pollution from here.
        webTestClient.delete().uri(PATH + "/" + manifestId).exchange().expectStatus().isNoContent();
    }

    @Test
    void shouldAnswerNotFoundWhenTheStoredObjectIsMissingBehindAnExistingRow() {

        final UUID manifestId = createManifest();
        final UUID fileId = uploadFile(manifestId);
        final String fileUri = filePath(manifestId, fileId);
        final String key = database.sql("SELECT storage_key FROM manifest_file WHERE id = :id")
            .bind("id", fileId)
            .map(row -> row.get("storage_key", String.class))
            .one()
            .block();

        ReactorFlow.toMono(storage.delete(new FileRef(BUCKET, key))).block();

        webTestClient.get()
            .uri(fileUri)
            .exchange()
            .expectStatus()
            .isEqualTo(NOT_FOUND)
            .expectBody(String.class)
            .value(body -> assertThat(body).as("the framework's not-found body").contains("not_found"));
        webTestClient.delete().uri(fileUri).exchange().expectStatus().isNoContent();
        webTestClient.delete().uri(PATH + "/" + manifestId).exchange().expectStatus().isNoContent();
    }

    private static String filePath(final UUID manifestId, final UUID fileId) {

        return PATH + "/" + manifestId + "/files/" + fileId;
    }

    private UUID createManifest() {

        final ManifestView created = webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-1"))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ManifestView.class)
            .returnResult()
            .getResponseBody();

        assertThat(created).isNotNull();
        return created.id();
    }

    @Test
    void shouldListTheStoredFilesAndStayStableAcrossReads() {

        final UUID manifestId = createManifest();

        assertThat(listedFiles(manifestId)).as("a manifest with no attachments lists nothing").isEmpty();

        final UUID fileId = uploadFile(manifestId);
        final List<StoredFile> listed = listedFiles(manifestId);

        assertThat(listed).as("the listing names the uploaded file, which is how a caller learns its id")
            .singleElement()
            .satisfies(file -> {

                assertThat(file.id()).isEqualTo(fileId);
                assertThat(file.filename()).isEqualTo(FILENAME);
                assertThat(file.contentType()).isNotBlank();
                assertThat(file.size()).isEqualTo(CONTENT.length);
            });
        assertThat(listedFiles(manifestId)).as("an unordered listing would reshuffle between refreshes")
            .isEqualTo(listed);

        webTestClient.delete().uri(filePath(manifestId, fileId)).exchange().expectStatus().isNoContent();

        assertThat(listedFiles(manifestId)).as("a deleted attachment leaves the listing").isEmpty();
    }

    @Test
    void shouldListEveryAttachmentOfTheManifestOnce() {

        // Two rows is what tells a listing apart from a lookup: one that stopped after the first row, or
        // repeated it, still answers correctly for a single attachment.
        final UUID manifestId = createManifest();
        final UUID first = uploadFile(manifestId, FILENAME);
        final UUID second = uploadFile(manifestId, SECOND_FILENAME);

        final List<StoredFile> listed = listedFiles(manifestId);

        assertThat(listed).extracting(StoredFile::id).containsExactlyInAnyOrder(first, second);
        assertThat(listed).extracting(StoredFile::filename).containsExactlyInAnyOrder(FILENAME, SECOND_FILENAME);
        assertThat(listedFiles(manifestId)).as("the order holds between reads").isEqualTo(listed);
    }

    private List<StoredFile> listedFiles(final UUID manifestId) {

        final List<StoredFile> listed = webTestClient.get()
            .uri(PATH + "/" + manifestId + FILES)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBodyList(StoredFile.class)
            .returnResult()
            .getResponseBody();

        if (listed == null) {

            return List.of();
        }
        return listed;
    }

    @Test
    void shouldRefuseAnUploadWhoseContentTypeIsNotDeclared() {

        // Arrange — the entity declares text/plain and application/pdf.
        final UUID manifestId = createManifest();
        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedByteArrayResource(CONTENT))
            .filename("payload.html")
            .contentType(MediaType.TEXT_HTML);

        // Act + Assert — the declared list is a promise the server has to keep, not a picker hint.
        webTestClient.post()
            .uri(PATH + "/" + manifestId + FILES)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange()
            .expectStatus()
            .isEqualTo(UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void shouldRefuseAnUploadLargerThanTheDeclaredMaximum() {

        // Arrange — the entity declares a 1KB ceiling.
        final UUID manifestId = createManifest();
        final byte[] oversized = new byte[OVERSIZED_BYTES];
        Arrays.fill(oversized, (byte) 'x');
        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedByteArrayResource(oversized)).filename(FILENAME).contentType(MediaType.TEXT_PLAIN);

        // Act + Assert
        webTestClient.post()
            .uri(PATH + "/" + manifestId + FILES)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange()
            .expectStatus()
            .isEqualTo(CONTENT_TOO_LARGE);
    }

    private UUID uploadFile(final UUID manifestId) {

        return uploadFile(manifestId, FILENAME);
    }

    private UUID uploadFile(final UUID manifestId, final String filename) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedByteArrayResource(CONTENT)).filename(filename);

        return webTestClient.post()
            .uri(PATH + "/" + manifestId + FILES)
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
     * A byte-array resource that reports a filename, so the multipart part
     * carries the original name the download echoes back.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedByteArrayResource extends ByteArrayResource {

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes the file bytes.
         */
        NamedByteArrayResource(final byte[] bytes) {

            super(bytes);
        }

        @Override
        public String getFilename() {

            return FILENAME;
        }
    }

    /**
     * Minimal view of a {@code Manifest} response body for serialization in
     * the test client.
     *
     * @param id        The manifest id (absent on create requests).
     * @param reference The manifest reference.
     */
    private record ManifestView(@Nullable UUID id, @Nullable String reference) {}
}
