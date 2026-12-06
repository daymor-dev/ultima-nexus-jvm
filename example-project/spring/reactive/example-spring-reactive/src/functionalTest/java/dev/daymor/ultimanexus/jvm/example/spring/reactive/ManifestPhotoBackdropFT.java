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

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.file.image.ImageDimensions;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for {@code derive = Derive.IN_BACKGROUND} on the reactive stack: a manifest's
 * {@code photoBackdrop} is rendered from its {@code photo} by a reactive job on the framework's R2DBC job queue,
 * after the upload is answered.
 *
 * <p>
 * Proves, against a running WebFlux server, a real PostgreSQL database, the reactive job worker and the host's
 * ffmpeg, that the derivation's state is readable until it succeeds, that the backdrop is then served at its
 * declared size, and that a photo replaced before its derivation ran leaves only the newest photo's backdrop —
 * never two.
 * </p>
 *
 * <p>
 * <strong>Needs ffmpeg.</strong> The renderer runs it as a child process, so this test fails at once, naming the
 * executable it looked for, on a host without it — see {@link FfmpegPrecondition}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestPhotoBackdropFT {

    /** The collection the {@code Manifest} entity is exposed at. */
    private static final String COLLECTION = "/api/manifests";

    /** The prefix of one manifest's address. */
    private static final String PATH = COLLECTION + "/";

    /** The photo attachment's segment. */
    private static final String PHOTO = "/photo";

    /** The attachment derived in the background's segment. */
    private static final String BACKDROP_SEGMENT = "/photoBackdrop";

    /** The state of a derivation whose backdrop is stored. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The uploaded photo's name. */
    private static final String FILENAME = "photo.png";

    /** The uploaded photo's width. */
    private static final int PHOTO_WIDTH = 96;

    /** The uploaded photo's height. */
    private static final int PHOTO_HEIGHT = 64;

    /** The backdrop's height: its declared width cut to 16:9. */
    private static final int BACKDROP_HEIGHT = 360;

    /** How long a derivation may take to succeed, polled well above the worker's poll interval. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(60);

    /** How often a derivation's state is read while waiting. */
    private static final Duration POLL = Duration.ofMillis(250);

    /** How long the backdrop must stay as it is once settled, to outlast a replaced job still running. */
    private static final Duration STEADY = Duration.ofSeconds(2);

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeAll
    static void requireFfmpeg() {

        FfmpegPrecondition.requireFfmpeg();
    }

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldServeTheBackdropOnceItsDerivationSucceeded() throws IOException {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID photoId = uploadPhoto(manifestId, png());

        // Act
        final Map<?, ?> status = awaitSucceeded(manifestId);
        final byte[] backdrop = backdrop(manifestId);
        removePhotoAndManifest(manifestId, photoId);

        // Assert
        assertThat(status.get("attempts")).as("the first attempt derived it, and nothing failed").isEqualTo(1);
        assertThat(ImageDimensions.of(backdrop)).as("rendered at its declared width, cut to 16:9")
            .isEqualTo(new ImageDimensions(Manifest.BACKDROP_WIDTH, BACKDROP_HEIGHT));
    }

    // A newer photo replaces a derivation of the older one still waiting, and a job already running takes back
    // what it wrote once it finds its photo replaced: either way, only the newest photo keeps a backdrop.
    @Test
    void shouldKeepOnlyTheNewestBackdropWhenThePhotoIsReplacedBeforeItsDerivationRan() throws IOException {

        // Arrange
        final UUID manifestId = createManifest();
        uploadPhoto(manifestId, png());
        final UUID newest = uploadPhoto(manifestId, png());

        // Act
        awaitSucceeded(manifestId);
        await().atMost(SETTLE_TIMEOUT).during(STEADY).pollInterval(POLL).until(() -> listed(manifestId).size() == 1);
        final List<StoredFile> listed = listed(manifestId);
        removePhotoAndManifest(manifestId, newest);

        // Assert
        assertThat(listed).as("the backdrop read is the newest photo's, and there is exactly one").hasSize(1);
    }

    private Map<?, ?> awaitSucceeded(final UUID manifestId) {

        return await().atMost(SETTLE_TIMEOUT)
            .pollInterval(POLL)
            .until(() -> derivation(manifestId), status -> SUCCEEDED.equals(status.get("state")));
    }

    private Map<?, ?> derivation(final UUID manifestId) {

        return Objects.requireNonNull(webTestClient.get()
            .uri(PATH + manifestId + BACKDROP_SEGMENT + "/derivation")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(Map.class)
            .returnResult()
            .getResponseBody());
    }

    private byte[] backdrop(final UUID manifestId) {

        return Objects.requireNonNull(webTestClient.get()
            .uri(PATH + manifestId + BACKDROP_SEGMENT + "/variants/" + ManifestPhotoBackdropImageRenditions.VARIANT_640)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(MediaType.parseMediaType("image/webp"))
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private List<StoredFile> listed(final UUID manifestId) {

        final List<StoredFile> files = webTestClient.get()
            .uri(PATH + manifestId + BACKDROP_SEGMENT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBodyList(StoredFile.class)
            .returnResult()
            .getResponseBody();

        if (files == null) {

            return List.of();
        }
        return files;
    }

    private UUID uploadPhoto(final UUID manifestId, final byte[] png) {

        return Objects.requireNonNull(webTestClient.post()
            .uri(PATH + manifestId + PHOTO)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(photoPart(png)))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    // The manifests live in the table the generated ManifestFT paginates over, in a shared context, so each test
    // removes what it created; the photo goes first and takes its derived files with it.
    private void removePhotoAndManifest(final UUID manifestId, final UUID photoId) {

        webTestClient.delete().uri(PATH + manifestId + PHOTO + "/" + photoId).exchange().expectStatus().isNoContent();
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();
    }

    private UUID createManifest() {

        final ManifestView created = webTestClient.post()
            .uri(COLLECTION)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-BACKDROP_SEGMENT"))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ManifestView.class)
            .returnResult()
            .getResponseBody();

        return Objects.requireNonNull(created).id();
    }

    private static MultiValueMap<String, HttpEntity<?>> photoPart(final byte[] bytes) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedPhoto(bytes)).filename(FILENAME).contentType(MediaType.IMAGE_PNG);

        return builder.build();
    }

    private static byte[] png() throws IOException {

        final BufferedImage image = new BufferedImage(PHOTO_WIDTH, PHOTO_HEIGHT, BufferedImage.TYPE_INT_RGB);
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
    private static final class NamedPhoto extends ByteArrayResource {

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes the file bytes.
         */
        NamedPhoto(final byte[] bytes) {

            super(bytes);
        }

        @Override
        public String getFilename() {

            return FILENAME;
        }
    }

    /**
     * Minimal view of a {@code Manifest} response body.
     *
     * @param id        The manifest id (absent on create requests).
     * @param reference The manifest reference.
     */
    private record ManifestView(@Nullable UUID id, @Nullable String reference) {}
}
