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
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.jspecify.annotations.Nullable;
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

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for server-computed attachments on the reactive stack: the manifest's
 * {@code seal} holds one PNG checked by an inspector, and its {@code sealPreview} thumbnails are derived
 * from it by the server.
 *
 * <p>
 * Proves, against a running WebFlux server and a real PostgreSQL database, that an upload answered
 * {@code 201} is one whose previews exist; that bytes which only claim to be a PNG are refused with
 * {@code 415} and leave neither a seal nor a preview behind; that a second seal replaces the first and
 * its previews; that the current seal and each preview are read without a file id, revalidating with
 * {@code 304}; that no client can write the derived attachment; and that removing the seal removes its
 * previews.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class ManifestSealFT {

    /** The collection the {@code Manifest} entity is exposed at. */
    private static final String COLLECTION = "/api/manifests";

    /** The prefix of one manifest's address. */
    private static final String PATH = COLLECTION + "/";

    /** The seal attachment's segment. */
    private static final String SEAL = "/seal";

    /** The derived preview attachment's segment. */
    private static final String PREVIEWS = "/sealPreview";

    /** The path segment a derived file is read by name under. */
    private static final String VARIANTS = "/variants/";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The uploaded seal's name. */
    private static final String FILENAME = "seal.png";

    /** The side of the uploaded seal, in pixels. */
    private static final int SEAL_SIDE = 32;

    /** The status an upload the inspector refuses answers with. */
    private static final int UNSUPPORTED_MEDIA_TYPE = HttpStatus.UNSUPPORTED_MEDIA_TYPE.value();

    /** The status a write to the derived attachment answers with: the path serves reads only. */
    private static final int METHOD_NOT_ALLOWED = HttpStatus.METHOD_NOT_ALLOWED.value();

    /** The status a revalidation of an unchanged preview answers with. */
    private static final int NOT_MODIFIED = HttpStatus.NOT_MODIFIED.value();

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldRenderEveryPreviewBeforeAnsweringTheUpload() throws IOException {

        final UUID manifestId = createManifest();
        final UUID sealId = uploadSeal(manifestId, png());

        final List<Integer> sides = List.of(widthOf(preview(manifestId, SealPreviews.SMALL)),
            widthOf(preview(manifestId, SealPreviews.LARGE)));
        removeSealAndManifest(manifestId, sealId);

        assertThat(sides).as("an upload answered 201 is one whose previews exist")
            .containsExactly(SealPreviews.SMALL_SIDE, SealPreviews.LARGE_SIDE);
    }

    @Test
    void shouldServeTheCurrentSealWithoutItsId() throws IOException {

        final UUID manifestId = createManifest();
        final byte[] seal = png();
        final UUID sealId = uploadSeal(manifestId, seal);

        final byte[] current = webTestClient.get()
            .uri(PATH + manifestId + SEAL + "/current")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();
        removeSealAndManifest(manifestId, sealId);

        assertThat(current).isEqualTo(seal);
    }

    @Test
    void shouldReplaceTheSealAndItsPreviewsWhenAnotherIsUploaded() throws IOException {

        final UUID manifestId = createManifest();
        uploadSeal(manifestId, png());
        final List<UUID> firstPreviews = listed(manifestId, PREVIEWS);
        final UUID secondId = uploadSeal(manifestId, png());

        final List<UUID> seals = listed(manifestId, SEAL);
        final List<UUID> secondPreviews = listed(manifestId, PREVIEWS);
        removeSealAndManifest(manifestId, secondId);

        assertThat(List.of(seals, secondPreviews.size(), secondPreviews.stream().noneMatch(firstPreviews::contains)))
            .as("the seal holds one file, and the previews derived from a replaced seal go with it")
            .containsExactly(List.of(secondId), 2, true);
    }

    @Test
    void shouldRefuseBytesThatAreNotPngAndKeepNothing() {

        final UUID manifestId = createManifest();

        webTestClient.post()
            .uri(PATH + manifestId + SEAL)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(sealPart("not a picture".getBytes(StandardCharsets.UTF_8))))
            .exchange()
            .expectStatus()
            .isEqualTo(UNSUPPORTED_MEDIA_TYPE);
        final List<List<UUID>> kept = List.of(listed(manifestId, SEAL), listed(manifestId, PREVIEWS));
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();

        assertThat(kept).as("a refused upload stores nothing and records no row").containsOnly(List.of());
    }

    @Test
    void shouldAnswerNotModifiedWhenThePreviewIsUnchanged() throws IOException {

        final UUID manifestId = createManifest();
        final UUID sealId = uploadSeal(manifestId, png());
        final String previewUri = PATH + manifestId + PREVIEWS + VARIANTS + SealPreviews.SMALL;
        final String tag = webTestClient.get()
            .uri(previewUri)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(byte[].class)
            .returnResult()
            .getResponseHeaders()
            .getETag();

        final int status = webTestClient.get()
            .uri(previewUri)
            .header(HttpHeaders.IF_NONE_MATCH, Objects.requireNonNull(tag))
            .exchange()
            .expectBody(byte[].class)
            .returnResult()
            .getStatus()
            .value();
        removeSealAndManifest(manifestId, sealId);

        assertThat(status).isEqualTo(NOT_MODIFIED);
    }

    @Test
    void shouldOfferNoUploadToTheDerivedAttachment() throws IOException {

        final UUID manifestId = createManifest();

        webTestClient.post()
            .uri(PATH + manifestId + PREVIEWS)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(sealPart(png())))
            .exchange()
            .expectStatus()
            .isEqualTo(METHOD_NOT_ALLOWED);
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();
    }

    @Test
    void shouldRemoveThePreviewsWithTheirSeal() throws IOException {

        final UUID manifestId = createManifest();
        final UUID sealId = uploadSeal(manifestId, png());

        webTestClient.delete().uri(PATH + manifestId + SEAL + "/" + sealId).exchange().expectStatus().isNoContent();
        final List<UUID> previews = listed(manifestId, PREVIEWS);
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();

        assertThat(previews).as("files derived from a removed seal are removed with it").isEmpty();
    }

    private byte[] preview(final UUID manifestId, final String variant) {

        return webTestClient.get()
            .uri(PATH + manifestId + PREVIEWS + VARIANTS + variant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(MediaType.IMAGE_PNG)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();
    }

    private List<UUID> listed(final UUID manifestId, final String attachment) {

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
        return files.stream().map(StoredFile::id).toList();
    }

    private UUID uploadSeal(final UUID manifestId, final byte[] png) {

        return webTestClient.post()
            .uri(PATH + manifestId + SEAL)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(sealPart(png)))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody();
    }

    // The manifests live in the table the generated ManifestFT paginates over, in a shared context, so
    // each test removes what it created; the seal goes first and takes its previews with it.
    private void removeSealAndManifest(final UUID manifestId, final UUID sealId) {

        webTestClient.delete().uri(PATH + manifestId + SEAL + "/" + sealId).exchange().expectStatus().isNoContent();
        webTestClient.delete().uri(PATH + manifestId).exchange().expectStatus().isNoContent();
    }

    private UUID createManifest() {

        final ManifestView created = webTestClient.post()
            .uri(COLLECTION)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new ManifestView(null, "MANIFEST-SEAL"))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(ManifestView.class)
            .returnResult()
            .getResponseBody();

        return Objects.requireNonNull(created).id();
    }

    private static MultiValueMap<String, HttpEntity<?>> sealPart(final byte[] bytes) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedSeal(bytes)).filename(FILENAME).contentType(MediaType.IMAGE_PNG);

        return builder.build();
    }

    private static byte[] png() throws IOException {

        final BufferedImage image = new BufferedImage(SEAL_SIDE, SEAL_SIDE, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, UUID.randomUUID().hashCode());
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return encoded.toByteArray();
    }

    private static int widthOf(final byte[] png) throws IOException {

        return ImageIO.read(new ByteArrayInputStream(png)).getWidth();
    }

    /**
     * A byte-array resource that reports a filename, so the multipart part carries one.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedSeal extends ByteArrayResource {

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes the file bytes.
         */
        NamedSeal(final byte[] bytes) {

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
