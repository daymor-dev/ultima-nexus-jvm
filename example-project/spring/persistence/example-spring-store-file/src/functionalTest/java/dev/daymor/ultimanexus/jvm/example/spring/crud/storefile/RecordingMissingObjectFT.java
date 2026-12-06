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
import java.util.Map;
import java.util.Objects;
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

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test of a file row whose object is gone from the store: the download answers the same
 * {@code 404} and body as a row that does not exist, on the audio and the artwork endpoints, instead of
 * a {@code 500} that reads as a server fault.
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
class RecordingMissingObjectFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** The code the framework's not-found body carries. */
    private static final String NOT_FOUND_CODE = "not_found";

    /** The audio attachment's path segment. */
    private static final String AUDIO = "audio";

    /** The artwork attachment's path segment. */
    private static final String ARTWORK = "artwork";

    /** The bucket the audio attachment stores into. */
    private static final String AUDIO_BUCKET = "recording_audio";

    /** The bucket the artwork attachment stores into. */
    private static final String ARTWORK_BUCKET = "recording_artwork";

    /** The side of the cover the test builds. */
    private static final int SIDE = 48;

    /** Calls the application as a client does. */
    @Autowired
    private RestTestClient client;

    /** The object store the application writes to. */
    @Autowired
    private FileStoragePort storage;

    /** The generated service writing the recording's audio. */
    @Autowired
    private RecordingAudioFileAttachments audio;

    /** The generated service writing the recording's artwork. */
    @Autowired
    private RecordingArtworkFileAttachments artwork;

    @BeforeAll
    static void requireFfmpeg() {

        FfmpegPrecondition.requireFfmpeg();
    }

    @Test
    void shouldAnswerNotFoundWhenAudioObjectIsMissing() {

        // Arrange
        final UUID recordingId = createRecording();
        final RecordingAudioFileEntity stored
            = audio.attach(recordingId, UploadedFile.ofBytes("song.mp3", "audio/mpeg", new byte[] {
                1, 2, 3, 4
            }));

        // Act
        storage.delete(new FileRef(AUDIO_BUCKET, stored.getStorageKey()));
        final String missingObjectBody = bodyOf(path(recordingId, AUDIO, stored.getId()));
        client.delete().uri(path(recordingId, AUDIO, stored.getId())).exchange().expectStatus().isNoContent();
        client.delete().uri(COLLECTION + "/" + recordingId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(missingObjectBody).as("a row without its object answers with the framework's not-found body")
            .contains(NOT_FOUND_CODE);
    }

    @Test
    void shouldAnswerNotFoundWhenArtworkObjectIsMissing() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();
        final RecordingArtworkFileEntity stored = artwork.attach(recordingId, cover());

        // Act
        storage.delete(new FileRef(ARTWORK_BUCKET, stored.getStorageKey()));
        final String byId = bodyOf(path(recordingId, ARTWORK, stored.getId()));
        final String current = bodyOf(COLLECTION + "/" + recordingId + "/" + ARTWORK + "/current");
        client.delete().uri(path(recordingId, ARTWORK, stored.getId())).exchange().expectStatus().isNoContent();
        client.delete().uri(COLLECTION + "/" + recordingId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(byId).contains(NOT_FOUND_CODE);
        assertThat(current).contains(NOT_FOUND_CODE);
    }

    private String bodyOf(final String uri) {

        return Objects.requireNonNull(client.get()
            .uri(uri)
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody());
    }

    private static String path(final UUID recordingId, final String attachment, final UUID fileId) {

        return COLLECTION + "/" + recordingId + "/" + attachment + "/" + fileId;
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Missing object story"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    private static UploadedFile cover() throws IOException {

        final BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return UploadedFile.ofBytes("missing.png", MediaType.IMAGE_PNG_VALUE, encoded.toByteArray());
    }
}
