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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentStored;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test of a recording's artwork attached by the server: a cover found for itself yields to one already
 * there, every stored file is announced to the application, and so is every file removed through the generated
 * route — once, without the renditions that go with it, and never for a removal that found nothing.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The same configuration the generated suites of this application boot with, so the context is shared.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class RecordingArtworkAttachFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** A recording's own path, followed by its id. */
    private static final String PATH = "/api/recordings/";

    /** The entity the attachments belong to. */
    private static final String RECORDING = "Recording";

    /** The name of the cover the removal test attaches. */
    private static final String REMOVED_COVER = "removed.png";

    /** The artwork attachment's path segment. */
    private static final String ARTWORK = "artwork";

    /** The artwork listing beneath a recording's path. */
    private static final String ARTWORK_LIST = "/artwork";

    /** One artwork file beneath a recording's path, followed by the file's id. */
    private static final String ARTWORK_FILE = "/artwork/";

    /** The side of the covers the test builds. */
    private static final int SIDE = 48;

    /** Calls the application as a client does. */
    @Autowired
    private RestTestClient client;

    /** The generated service writing the recording's artwork. */
    @Autowired
    private RecordingArtworkFileAttachments artwork;

    /** The application's listener on stored files. */
    @Autowired
    private StoredFileAudit audit;

    @BeforeAll
    static void requireFfmpeg() {

        FfmpegPrecondition.requireFfmpeg();
    }

    @Test
    void shouldFillAnEmptyArtworkAndLeaveTakenOneAlone() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();

        // Act
        final Optional<RecordingArtworkFileEntity> first = artwork.attachIfEmpty(recordingId, cover("chosen.png"));
        final Optional<RecordingArtworkFileEntity> second = artwork.attachIfEmpty(recordingId, cover("extracted.png"));
        final List<?> kept = listed(recordingId);
        first.ifPresent(stored -> remove(recordingId, stored.getId()));

        // Assert
        assertThat(first).as("an empty artwork is filled").isPresent();
        assertThat(second).as("a taken artwork is left alone").isEmpty();
        assertThat(kept).as("the second cover took back everything it wrote").hasSize(1);
    }

    @Test
    void shouldAnnounceEveryStoredFileToTheApplication() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();

        // Act
        final RecordingArtworkFileEntity stored = artwork.attach(recordingId, cover("announced.png"));
        final List<AttachmentStored> announced = audit.recent();
        remove(recordingId, stored.getId());

        // Assert
        assertThat(announced).as("the file is announced once recorded and current").anySatisfy(event -> {

            assertThat(event.isOf(RECORDING, ARTWORK)).isTrue();
            assertThat(event.ownerId()).isEqualTo(recordingId);
            assertThat(event.file().id()).isEqualTo(stored.getId());
        });
    }

    @Test
    void shouldAnnounceTheRemovedFileOnceWhenItIsDetachedThroughTheRoute() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();
        final RecordingArtworkFileEntity stored = artwork.attach(recordingId, cover(REMOVED_COVER));
        final String fileUri = PATH + recordingId + ARTWORK_FILE + stored.getId();

        // Act
        client.delete()
            .uri(PATH + recordingId + ARTWORK_FILE + UUID.randomUUID())
            .exchange()
            .expectStatus()
            .isNotFound();
        client.delete().uri(fileUri).exchange().expectStatus().isNoContent();
        client.delete().uri(fileUri).exchange().expectStatus().isNotFound();
        final List<AttachmentRemoved> announced
            = audit.recentlyRemoved().stream().filter(removed -> recordingId.equals(removed.ownerId())).toList();
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(announced)
            .as("one removal: not the renditions that went with it, not the removals that found " + "nothing")
            .singleElement()
            .satisfies(removed -> {

                assertThat(removed.isOf(RECORDING, ARTWORK)).isTrue();
                assertThat(removed.uploadId()).isEqualTo(stored.getSourceId());
                assertThat(removed.file().id()).isEqualTo(stored.getId());
                assertThat(removed.file().filename()).isEqualTo(REMOVED_COVER);
                assertThat(removed.object().key()).isEqualTo(stored.getStorageKey());
            });
    }

    // The recordings live in the table the generated suites page through, in a shared context, so each test
    // removes what it created; the cover goes first and takes its renditions with it.
    private void remove(final UUID recordingId, final UUID coverId) {

        client.delete().uri(PATH + recordingId + ARTWORK_FILE + coverId).exchange().expectStatus().isNoContent();
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();
    }

    private List<?> listed(final UUID recordingId) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + recordingId + ARTWORK_LIST)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(List.class)
            .returnResult()
            .getResponseBody());
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Attach story"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    private static UploadedFile cover(final String filename) throws IOException {

        final BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, filename.hashCode());
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return UploadedFile.ofBytes(filename, MediaType.IMAGE_PNG_VALUE, encoded.toByteArray());
    }
}
