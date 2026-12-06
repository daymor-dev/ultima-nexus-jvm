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
import java.nio.charset.StandardCharsets;
import java.util.List;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.file.image.ImageDimensions;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for {@code @ImageRenditions} on the reactive stack: the manifest's
 * {@code photo} holds one image, and its {@code photoThumbnail} renditions are rendered from it by the
 * generated derivation and the ffmpeg renderer.
 *
 * <p>
 * Proves, against a running WebFlux server, a real PostgreSQL database and the host's ffmpeg, that an
 * upload answered {@code 201} is one whose renditions exist, each a centred square of the size its variant
 * names, served as WebP and addressed by the constants the processor generates; and that bytes which are
 * not a decodable image are refused with {@code 415}, leaving neither a photo nor a rendition behind.
 * Overlapping uploads leave exactly one photo — one upload, with all of its renditions — because the
 * database decides which is current.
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
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestPhotoFT {

    /** The collection the {@code Manifest} entity is exposed at. */
    private static final String COLLECTION = "/api/manifests";

    /** The prefix of one manifest's address. */
    private static final String PATH = COLLECTION + "/";

    /** The photo attachment's segment. */
    private static final String PHOTO = "/photo";

    /** The derived rendition attachment's segment. */
    private static final String THUMBNAILS = "/photoThumbnail";

    /** The path segment a derived file is read by name under. */
    private static final String VARIANTS = "/variants/";

    /** The caching a stored file is served under: reused only after the server confirms it. */
    private static final String REVALIDATED = "no-cache, private";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The uploaded photo's name. */
    private static final String FILENAME = "photo.png";

    /** The uploaded photo's width: wider than tall, so the square is cut from its centre. */
    private static final int PHOTO_WIDTH = 96;

    /** The uploaded photo's height. */
    private static final int PHOTO_HEIGHT = 64;

    /** How many uploads race for the manifest's one photo. */
    private static final int RACERS = 8;

    /** The media type every rendition is served as. */
    private static final MediaType WEBP = MediaType.parseMediaType("image/webp");

    /** The status an upload of bytes that are not an image answers with. */
    private static final int UNSUPPORTED_MEDIA_TYPE = HttpStatus.UNSUPPORTED_MEDIA_TYPE.value();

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
    void shouldRenderEverySquareBeforeAnsweringTheUpload() throws IOException {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID photoId = uploadPhoto(manifestId, png());

        // Act
        final List<ImageDimensions> renditions
            = List.of(ImageDimensions.of(rendition(manifestId, ManifestPhotoThumbnailImageRenditions.VARIANT_144)),
                ImageDimensions.of(rendition(manifestId, ManifestPhotoThumbnailImageRenditions.VARIANT_512)));
        removePhotoAndManifest(manifestId, photoId);

        // Assert
        assertThat(renditions).as("an upload answered 201 is one whose renditions exist, each of its size")
            .containsExactly(new ImageDimensions(Manifest.THUMBNAIL_SIDE, Manifest.THUMBNAIL_SIDE),
                new ImageDimensions(Manifest.DETAIL_SIDE, Manifest.DETAIL_SIDE));
    }

    @Test
    void shouldHaveTheBrowserRevalidateTheCurrentPhotoAndEveryRendition() throws IOException {

        // A replaced photo keeps its address, so a cache allowed to reuse the old bytes would keep showing the
        // photo that was replaced; no-cache makes every reuse ask first, and private keeps shared caches out.
        final UUID manifestId = createManifest();
        final UUID photoId = uploadPhoto(manifestId, png());

        webTestClient.get()
            .uri(PATH + manifestId + PHOTO + "/current")
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, REVALIDATED);
        webTestClient.get()
            .uri(PATH + manifestId + THUMBNAILS + VARIANTS + ManifestPhotoThumbnailImageRenditions.VARIANT_144)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, REVALIDATED);
        removePhotoAndManifest(manifestId, photoId);
    }

    @Test
    void shouldNameEveryRenditionByTheVariantItIsReadBy() throws IOException {

        // Arrange
        final UUID manifestId = createManifest();
        final UUID photoId = uploadPhoto(manifestId, png());

        // Act
        final List<String> names = listed(manifestId, THUMBNAILS).stream().map(StoredFile::filename).toList();
        removePhotoAndManifest(manifestId, photoId);

        // Assert
        assertThat(names).containsExactlyInAnyOrderElementsOf(ManifestPhotoThumbnailImageRenditions.SPEC.variants());
    }

    @Test
    void shouldKeepExactlyOneCompletePhotoWhenUploadsOverlap() {

        // Arrange
        final UUID manifestId = createManifest();

        // Act
        Flux.range(0, RACERS)
            .flatMap(racer -> Mono.fromCallable(() -> uploadPhoto(manifestId, png()))
                .subscribeOn(Schedulers.boundedElastic()), RACERS)
            .blockLast();
        final List<StoredFile> photos = listed(manifestId, PHOTO);
        final List<StoredFile> thumbnails = listed(manifestId, THUMBNAILS);
        removePhotoAndManifest(manifestId, photos.getFirst().id());

        // Assert
        assertThat(photos).as("one upload is current, never none and never two").hasSize(1);
        assertThat(thumbnails).as("every rendition of that upload, and only of that one")
            .hasSize(ManifestPhotoThumbnailImageRenditions.SPEC.sizes().size());
    }

    @Test
    void shouldRefuseBytesThatAreNotAnImageAndKeepNothing() {

        // Arrange
        final UUID manifestId = createManifest();

        // Act
        final int status = webTestClient.post()
            .uri(PATH + manifestId + PHOTO)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(photoPart("not a picture".getBytes(StandardCharsets.UTF_8))))
            .exchange()
            .expectBody(byte[].class)
            .returnResult()
            .getStatus()
            .value();
        final List<List<StoredFile>> kept = List.of(listed(manifestId, PHOTO), listed(manifestId, THUMBNAILS));
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(status).isEqualTo(UNSUPPORTED_MEDIA_TYPE);
        assertThat(kept).as("a refused upload stores nothing and records no row").containsOnly(List.of());
    }

    private byte[] rendition(final UUID manifestId, final String variant) {

        return Objects.requireNonNull(webTestClient.get()
            .uri(PATH + manifestId + THUMBNAILS + VARIANTS + variant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(WEBP)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private List<StoredFile> listed(final UUID manifestId, final String attachment) {

        final List<StoredFile> files = webTestClient.get()
            .uri(PATH + manifestId + attachment)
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

    // The manifests live in the table the generated ManifestFT paginates over, in a shared context, so
    // each test removes what it created; the photo goes first and takes its renditions with it.
    private void removePhotoAndManifest(final UUID manifestId, final UUID photoId) {

        webTestClient.delete().uri(PATH + manifestId + PHOTO + "/" + photoId).exchange().expectStatus().isNoContent();
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();
    }

    private UUID createManifest() {

        final ManifestView created = webTestClient.post()
            .uri(COLLECTION)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-PHOTO"))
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
