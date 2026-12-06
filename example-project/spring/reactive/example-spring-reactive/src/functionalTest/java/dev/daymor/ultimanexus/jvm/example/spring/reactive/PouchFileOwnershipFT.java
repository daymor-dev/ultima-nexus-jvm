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
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, on the reactive stack over R2DBC, that the files of an {@code @OwnedBy} row are exactly as visible as the
 * row: another courier holding the same role gets {@code 404} on every file route of a pouch that is not theirs (the
 * listing, a download, a byte range, the current seal, the derived previews and their variants, an upload, a seal
 * replacement, a removal), exactly what a pouch that does not exist answers; the many-owner lookup lists nothing for
 * it, as for a missing pouch; and a refused write stores, derives and announces nothing. The owner keeps every route,
 * and a shared pouch is read by every courier but written only by a dispatcher, the role {@code @OwnedBy} names for
 * shared rows.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class PouchFileOwnershipFT {

    /** The pouches' collection. */
    private static final String POUCHES = "/api/pouches";

    /** The plain files' segment. */
    private static final String FILES = "/files";

    /** The seal's segment. */
    private static final String SEAL_SEGMENT = "/seal";

    /** The derived previews' segment. */
    private static final String PREVIEWS = "/sealPreview";

    /** The current seal, below the seal's segment. */
    private static final String CURRENT = "/current";

    /** The small preview, below a pouch. */
    private static final String SMALL_PREVIEW = PREVIEWS + "/variants/" + SealPreviews.SMALL;

    /** The owning courier. */
    private static final String ALICE = "pouch-courier-alice";

    /** The other courier, holding the same role. */
    private static final String BOB = "pouch-courier-bob";

    /** The plain file's bytes. */
    private static final byte[] CONTENT = "pouch-owned-payload".getBytes(StandardCharsets.UTF_8);

    /** The plain file's name. */
    private static final String FILENAME = "owned.txt";

    /** The seal's name. */
    private static final String SEAL_NAME = "seal.png";

    /** The side of the generated seal. */
    private static final int SEAL_SIDE = 24;

    /** The first bytes of a file, asked for as a range. */
    private static final String FIRST_BYTES = "bytes=0-3";

    /** The multipart part every upload sends. */
    private static final String PART = "file";

    /** Builds the couriers' clients and creates their rows. */
    @Autowired
    private CourierFixtures couriers;

    /** The application's listener on removed pouch files. */
    @Autowired
    private PouchFileRemovals removals;

    @Test
    void shouldAnswerEveryFileRouteOfAnotherCouriersPouchAsForMissingOne() throws IOException {

        // Arrange
        final WebTestClient alice = couriers.clientFor(ALICE);
        final WebTestClient bob = couriers.clientFor(BOB);
        final UUID pouch = create(alice);
        final UUID file = upload(alice, pouch, FILES, text(), MediaType.TEXT_PLAIN);
        upload(alice, pouch, SEAL_SEGMENT, seal(), MediaType.IMAGE_PNG);
        final UUID missing = UUID.randomUUID();

        // Act
        final List<HttpStatus> strangers = List.of(get(bob, pouch + FILES), get(bob, pouch + FILES + "/" + file),
            ranged(bob, pouch + FILES + "/" + file), get(bob, pouch + SEAL_SEGMENT + CURRENT),
            get(bob, pouch + PREVIEWS), get(bob, pouch + SMALL_PREVIEW),
            post(bob, pouch, FILES, text(), MediaType.TEXT_PLAIN),
            post(bob, pouch, SEAL_SEGMENT, seal(), MediaType.IMAGE_PNG), delete(bob, pouch + FILES + "/" + file));
        final List<HttpStatus> missingRows = List.of(get(bob, missing + FILES),
            post(bob, missing, FILES, text(), MediaType.TEXT_PLAIN), delete(bob, missing + FILES + "/" + file));
        final List<StoredFile> lookedUp = lookup(bob, pouch);
        final List<HttpStatus> owner = List.of(get(alice, pouch + FILES), get(alice, pouch + FILES + "/" + file),
            ranged(alice, pouch + FILES + "/" + file), get(alice, pouch + SEAL_SEGMENT + CURRENT),
            get(alice, pouch + SMALL_PREVIEW));
        final List<StoredFile> ownLookup = lookup(alice, pouch);
        remove(alice, pouch);

        // Assert
        assertThat(strangers).as("another courier's pouch answers 404 on every file route")
            .containsOnly(HttpStatus.NOT_FOUND);
        assertThat(missingRows).as("exactly what a missing pouch answers").containsOnly(HttpStatus.NOT_FOUND);
        assertThat(lookedUp).as("the lookup lists nothing for a pouch out of reach").isEmpty();
        assertThat(owner).as("the owner keeps every route")
            .containsExactly(HttpStatus.OK, HttpStatus.OK, HttpStatus.PARTIAL_CONTENT, HttpStatus.OK, HttpStatus.OK);
        assertThat(ownLookup).extracting(StoredFile::id).containsExactly(file);
    }

    @Test
    void shouldStoreDeriveAndAnnounceNothingForRefusedWrites() throws IOException {

        // Arrange
        final WebTestClient alice = couriers.clientFor(ALICE);
        final WebTestClient bob = couriers.clientFor(BOB);
        final UUID pouch = create(alice);
        final UUID file = upload(alice, pouch, FILES, text(), MediaType.TEXT_PLAIN);
        final UUID sealId = upload(alice, pouch, SEAL_SEGMENT, seal(), MediaType.IMAGE_PNG);
        final List<UUID> previews = listed(alice, pouch, PREVIEWS);

        // Act
        post(bob, pouch, SEAL_SEGMENT, seal(), MediaType.IMAGE_PNG);
        post(bob, pouch, FILES, text(), MediaType.TEXT_PLAIN);
        delete(bob, pouch + FILES + "/" + file);
        final List<UUID> files = listed(alice, pouch, FILES);
        final List<UUID> seals = listed(alice, pouch, SEAL_SEGMENT);
        final List<UUID> previewsAfter = listed(alice, pouch, PREVIEWS);
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(alice, pouch);

        // Assert
        assertThat(files).as("the refused upload stored nothing, the refused removal kept the file")
            .containsExactly(file);
        assertThat(seals).as("the refused replacement kept the seal").containsExactly(sealId);
        assertThat(previewsAfter).as("nothing was derived from the refused seal").isEqualTo(previews);
        assertThat(announced).as("a refused removal announces nothing").isEmpty();
    }

    @Test
    void shouldLetEveryCourierReadSharedPouchButOnlyTheDispatcherWriteIt() {

        // Arrange
        final WebTestClient dispatcher = couriers.dispatcherClient();
        final WebTestClient bob = couriers.clientFor(BOB);
        final UUID pouch = create(dispatcher);
        final UUID file = upload(dispatcher, pouch, FILES, text(), MediaType.TEXT_PLAIN);

        // Act
        final List<HttpStatus> reads = List.of(get(bob, pouch + FILES), get(bob, pouch + FILES + "/" + file));
        final List<HttpStatus> writes
            = List.of(post(bob, pouch, FILES, text(), MediaType.TEXT_PLAIN), delete(bob, pouch + FILES + "/" + file));
        final List<AttachmentRemoved> refused = announcedFor(file);
        final HttpStatus removed = delete(dispatcher, pouch + FILES + "/" + file);
        final List<AttachmentRemoved> announced = announcedFor(file);
        remove(dispatcher, pouch);

        // Assert
        assertThat(reads).as("a shared pouch's files are read by every courier").containsOnly(HttpStatus.OK);
        assertThat(writes).as("but changed only by the dispatcher").containsOnly(HttpStatus.NOT_FOUND);
        assertThat(refused).isEmpty();
        assertThat(removed).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(announced).singleElement().satisfies(event -> assertThat(event.ownerId()).isEqualTo(pouch));
    }

    private UUID create(final WebTestClient client) {

        return UUID.fromString(CourierFixtures.idOf(client.post()
            .uri(POUCHES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("label", "P-" + UUID.randomUUID()))
            .exchange()));
    }

    private static void remove(final WebTestClient client, final UUID pouch) {

        client.delete().uri(POUCHES + "/" + pouch).exchange().expectStatus().isNoContent();
    }

    private static UUID upload(
        final WebTestClient client, final UUID pouch, final String segment, final NamedBytes bytes,
        final MediaType type) {

        return Objects.requireNonNull(multipart(client, pouch, segment, bytes, type).expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private static HttpStatus post(
        final WebTestClient client, final UUID pouch, final String segment, final NamedBytes bytes,
        final MediaType type) {

        return statusOf(multipart(client, pouch, segment, bytes, type));
    }

    private static WebTestClient.ResponseSpec multipart(
        final WebTestClient client, final UUID pouch, final String segment, final NamedBytes bytes,
        final MediaType type) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, bytes).filename(bytes.getFilename()).contentType(type);

        return client.post()
            .uri(POUCHES + "/" + pouch + segment)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange();
    }

    private static HttpStatus get(final WebTestClient client, final String path) {

        return statusOf(client.get().uri(POUCHES + "/" + path).exchange());
    }

    private static HttpStatus ranged(final WebTestClient client, final String path) {

        return statusOf(client.get().uri(POUCHES + "/" + path).header(HttpHeaders.RANGE, FIRST_BYTES).exchange());
    }

    private static HttpStatus delete(final WebTestClient client, final String path) {

        return statusOf(client.delete().uri(POUCHES + "/" + path).exchange());
    }

    private static HttpStatus statusOf(final WebTestClient.ResponseSpec response) {

        return HttpStatus.valueOf(response.returnResult().getStatus().value());
    }

    private static List<UUID> listed(final WebTestClient client, final UUID pouch, final String segment) {

        return Objects.requireNonNull(client.get()
            .uri(POUCHES + "/" + pouch + segment)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBodyList(StoredFile.class)
            .returnResult()
            .getResponseBody()).stream().map(StoredFile::id).toList();
    }

    private static List<StoredFile> lookup(final WebTestClient client, final UUID pouch) {

        return client.get()
            .uri(POUCHES + FILES + "/by-owners?ownerIds=" + pouch)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBodyList(StoredFile.class)
            .returnResult()
            .getResponseBody();
    }

    private List<AttachmentRemoved> announcedFor(final UUID file) {

        return removals.recent().stream().filter(removed -> removed.file().id().equals(file)).toList();
    }

    private static NamedBytes text() {

        return new NamedBytes(CONTENT, FILENAME);
    }

    private static NamedBytes seal() throws IOException {

        final BufferedImage image = new BufferedImage(SEAL_SIDE, SEAL_SIDE, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, UUID.randomUUID().hashCode());
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return new NamedBytes(encoded.toByteArray(), SEAL_NAME);
    }

    /**
     * Bytes reporting the file name the multipart part carries.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedBytes extends ByteArrayResource {

        /** The file name. */
        private final String name;

        /**
         * Creates the resource.
         *
         * @param bytes    the file's bytes.
         * @param filename the file's name.
         */
        NamedBytes(final byte[] bytes, final String filename) {

            super(bytes);
            this.name = filename;
        }

        @Override
        public String getFilename() {

            return name;
        }
    }
}
