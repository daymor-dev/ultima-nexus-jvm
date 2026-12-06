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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.file.image.ImageDimensions;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for {@code @ImageRenditions} on the servlet stack: a recording's
 * {@code artwork} holds one image, and its {@code artworkRendition} squares are rendered from it by the
 * generated derivation and the ffmpeg renderer.
 *
 * <p>
 * Proves, against a running server, a real PostgreSQL database and the host's ffmpeg, that an upload
 * answered {@code 201} is one whose renditions exist — each a centred square of the size its variant
 * names, served as WebP and addressed by the constants the processor generates — and that bytes which
 * are not a decodable image are refused with {@code 415}, keeping nothing. Overlapping uploads leave exactly
 * one artwork — one upload, with all of its renditions — because the database decides which is current.
 * </p>
 *
 * <p>
 * <strong>Needs ffmpeg.</strong> The renderer runs it as a child process, so this test fails at once,
 * naming the executable it looked for, on a host without it — see {@link FfmpegPrecondition}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The same configuration the generated suites of this application boot with, so the context is shared:
// nothing here is secured, and the framework's filter chain would otherwise ask for a credential.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class RecordingArtworkRenditionFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** The prefix of one recording's address. */
    private static final String PATH = COLLECTION + "/";

    /** The artwork attachment's segment. */
    private static final String ARTWORK = "/artwork";

    /** The derived rendition attachment's segment. */
    private static final String RENDITIONS = "/artworkRendition";

    /** The path segment of the read of the one current file. */
    private static final String CURRENT = "/current";

    /** The path segment a derived file is read by name under. */
    private static final String VARIANTS = "/variants/";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The uploaded cover's name. */
    private static final String FILENAME = "cover.png";

    /** The uploaded cover's width: wider than tall, so the square is cut from its centre. */
    private static final int COVER_WIDTH = 96;

    /** The uploaded cover's height. */
    private static final int COVER_HEIGHT = 64;

    /** How many uploads race for the recording's one artwork. */
    private static final int RACERS = 8;

    /** The caching a stored file is served under: reused only after the server confirms it. */
    private static final String REVALIDATED = "no-cache, private";

    /** The media type every rendition is served as. */
    private static final MediaType WEBP = MediaType.parseMediaType("image/webp");

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    @BeforeAll
    static void requireFfmpeg() {

        FfmpegPrecondition.requireFfmpeg();
    }

    @Test
    void shouldRenderEverySquareBeforeAnsweringTheUpload() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();
        final UUID coverId = uploadCover(recordingId, png());

        // Act
        final List<ImageDimensions> renditions
            = List.of(ImageDimensions.of(rendition(recordingId, RecordingArtworkRenditionImageRenditions.VARIANT_144)),
                ImageDimensions.of(rendition(recordingId, RecordingArtworkRenditionImageRenditions.VARIANT_512)),
                ImageDimensions.of(rendition(recordingId, RecordingArtworkRenditionImageRenditions.VARIANT_840)));
        removeCoverAndRecording(recordingId, coverId);

        // Assert
        assertThat(renditions).as("an upload answered 201 is one whose renditions exist, each of its size")
            .containsExactlyElementsOf(RecordingArtworkRenditionImageRenditions.SPEC.sizes()
                .stream()
                .map(side -> new ImageDimensions(side, side))
                .toList());
    }

    @Test
    void shouldHaveTheBrowserRevalidateTheCurrentArtworkAndEveryRendition() throws IOException {

        // Replaced artwork keeps its address, so a cache allowed to reuse the old bytes would keep showing the
        // cover that was replaced; no-cache makes every reuse ask first, and private keeps shared caches out.
        final UUID recordingId = createRecording();
        final UUID coverId = uploadCover(recordingId, png());

        client.get()
            .uri(PATH + recordingId + ARTWORK + CURRENT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, REVALIDATED);
        client.get()
            .uri(PATH + recordingId + RENDITIONS + VARIANTS + RecordingArtworkRenditionImageRenditions.VARIANT_144)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, REVALIDATED);
        removeCoverAndRecording(recordingId, coverId);
    }

    // A recording without a cover is not an error: a list of recordings, some without a cover, must not make the
    // client log one failed request per row. The reads by purpose answer 204 No Content (RFC 9110 15.3.5); a file
    // asked for by an identifier that is not there stays a 404.
    @Test
    void shouldAnswerNoContentForRecordingWithoutCoverAndNotFoundForFileThatIsNotThere() {

        // Arrange
        final UUID recordingId = createRecording();

        // Act
        client.get().uri(PATH + recordingId + ARTWORK + CURRENT).exchange().expectStatus().isNoContent();
        client.get()
            .uri(PATH + recordingId + RENDITIONS + VARIANTS + RecordingArtworkRenditionImageRenditions.VARIANT_144)
            .exchange()
            .expectStatus()
            .isNoContent();
        client.get().uri(PATH + recordingId + ARTWORK + "/" + UUID.randomUUID()).exchange().expectStatus().isNotFound();
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();
    }

    // 204 says the recording exists and holds no cover: a recording that does not exist is a 404 on both reads, and a
    // variant name the entity does not declare is a 404 even for a recording that exists.
    @Test
    void shouldAnswerNotFoundForUnknownRecordAndForUndeclaredVariantNotNoContent() {

        // Arrange
        final UUID recordingId = createRecording();
        final UUID missingId = UUID.randomUUID();

        // Act and assert
        client.get().uri(PATH + missingId + ARTWORK + CURRENT).exchange().expectStatus().isNotFound();
        client.get()
            .uri(PATH + missingId + RENDITIONS + VARIANTS + RecordingArtworkRenditionImageRenditions.VARIANT_144)
            .exchange()
            .expectStatus()
            .isNotFound();
        client.get().uri(PATH + recordingId + RENDITIONS + VARIANTS + "7.webp").exchange().expectStatus().isNotFound();
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();
    }

    // The published contract lists the variants the declaration fixes, so a client of the document picks one
    // of them instead of guessing a name the server answers with 404.
    @Test
    void shouldPublishTheRenditionVariantsInTheApiDocument() {

        // Act
        final String document = Objects.requireNonNull(client.get()
            .uri("/v3/api-docs")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody());

        // Assert
        assertThat(document).contains(
            "\"enum\":[\"" + String.join("\",\"", RecordingArtworkRenditionImageRenditions.SPEC.variants()) + "\"]");
    }

    @Test
    void shouldRefuseBytesThatAreNotAnImageAndKeepNothing() {

        // Arrange
        final UUID recordingId = createRecording();

        // Act
        client.post()
            .uri(PATH + recordingId + ARTWORK)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(coverPart("not a picture".getBytes(StandardCharsets.UTF_8)))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        final List<List<?>> kept = List.of(listed(recordingId, ARTWORK), listed(recordingId, RENDITIONS));
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(kept).as("a refused upload stores nothing and records no row").containsOnly(List.of());
    }

    @Test
    void shouldKeepExactlyOneCompleteArtworkWhenUploadsOverlap() throws InterruptedException, ExecutionException {

        // Arrange
        final UUID recordingId = createRecording();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<UUID>> uploads = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            uploads.add(() -> {

                final byte[] cover = png();
                start.await();
                return uploadCover(recordingId, cover);
            });
        }

        // Act
        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<UUID> upload: executor.invokeAll(uploads)) {

                upload.get();
            }
        }
        final List<?> covers = listed(recordingId, ARTWORK);
        final List<?> renditions = listed(recordingId, RENDITIONS);
        final UUID current = UUID.fromString(String.valueOf(((Map<?, ?>) covers.getFirst()).get("id")));
        removeCoverAndRecording(recordingId, current);

        // Assert
        assertThat(covers).as("one upload is current, never none and never two").hasSize(1);
        assertThat(renditions).as("every rendition of that upload, and only of that one")
            .hasSize(RecordingArtworkRenditionImageRenditions.SPEC.sizes().size());
    }

    private byte[] rendition(final UUID recordingId, final String variant) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + recordingId + RENDITIONS + VARIANTS + variant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(WEBP)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private List<?> listed(final UUID recordingId, final String attachment) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + recordingId + attachment)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(List.class)
            .returnResult()
            .getResponseBody());
    }

    private UUID uploadCover(final UUID recordingId, final byte[] png) {

        return Objects.requireNonNull(client.post()
            .uri(PATH + recordingId + ARTWORK)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(coverPart(png))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    // The recordings live in the table the generated suites page through, in a shared context, so each test
    // removes what it created; the cover goes first and takes its renditions with it.
    private void removeCoverAndRecording(final UUID recordingId, final UUID coverId) {

        client.delete().uri(PATH + recordingId + ARTWORK + "/" + coverId).exchange().expectStatus().isNoContent();
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Cover story"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    private static MultiValueMap<String, HttpEntity<?>> coverPart(final byte[] bytes) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedCover(bytes)).filename(FILENAME).contentType(MediaType.IMAGE_PNG);

        return builder.build();
    }

    private static byte[] png() throws IOException {

        final BufferedImage image = new BufferedImage(COVER_WIDTH, COVER_HEIGHT, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, UUID.randomUUID().hashCode());
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return encoded.toByteArray();
    }

    /**
     * A byte-array resource that reports a filename, so the multipart part carries one.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedCover extends ByteArrayResource {

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes the file bytes.
         */
        NamedCover(final byte[] bytes) {

            super(bytes);
        }

        @Override
        public String getFilename() {

            return FILENAME;
        }
    }
}
