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
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.file.image.ImageDimensions;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for {@code derive = Derive.IN_BACKGROUND} on the servlet stack: a recording's
 * {@code artworkBackdrop} is rendered from its {@code artwork} by a job on the framework's queue, after the
 * upload is answered.
 *
 * <p>
 * Proves, against a running server, a real PostgreSQL database, the job worker and the host's ffmpeg, that the
 * upload answers {@code 201} before the backdrop exists, that the derivation's state is readable until it
 * succeeds, that the backdrop is then served at its declared size, and that an artwork replaced before its
 * derivation ran leaves only the newest artwork's backdrop — never two.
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
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The same configuration the generated suites of this application boot with, so the context is shared:
// nothing here is secured, and the framework's filter chain would otherwise ask for a credential.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class RecordingArtworkBackdropFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** The prefix of one recording's address. */
    private static final String PATH = COLLECTION + "/";

    /** The artwork attachment's segment. */
    private static final String ARTWORK = "/artwork";

    /** The attachment derived in the background's segment. */
    private static final String BACKDROP_SEGMENT = "/artworkBackdrop";

    /** The path segment the background derivation's state is read at. */
    private static final String DERIVATION_SEGMENT = "/derivation";

    /** The state of a derivation whose backdrop is stored. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** The state key of a derivation's status. */
    private static final String STATE = "state";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The uploaded cover's name. */
    private static final String FILENAME = "cover.png";

    /** The uploaded cover's width. */
    private static final int COVER_WIDTH = 96;

    /** The uploaded cover's height. */
    private static final int COVER_HEIGHT = 64;

    /** The backdrop's height: its declared width cut to 16:9. */
    private static final int BACKDROP_HEIGHT = 360;

    /** How long a derivation may take to succeed, polled well above the worker's poll interval. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(60);

    /** How often a derivation's state is read while waiting. */
    private static final Duration POLL = Duration.ofMillis(250);

    /** How long the backdrop rows must stay as they are once settled, to outlast a replaced job still running. */
    private static final Duration STEADY = Duration.ofSeconds(2);

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** The application's database, read to count the rows no endpoint shows. */
    @Autowired
    private DataSource dataSource;

    @BeforeAll
    static void requireFfmpeg() {

        FfmpegPrecondition.requireFfmpeg();
    }

    @Test
    void shouldAnswerTheUploadThenServeTheBackdropOnceItsDerivationSucceeded() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();
        final UUID coverId = uploadCover(recordingId, png());

        // Act
        final Map<?, ?> status = awaitDerivation(recordingId, SUCCEEDED);
        final byte[] backdrop = backdrop(recordingId);
        removeCoverAndRecording(recordingId, coverId);

        // Assert
        assertThat(status.get("attempts")).as("the first attempt derived it, and nothing failed").isEqualTo(1);
        assertThat(ImageDimensions.of(backdrop)).as("rendered at its declared width, cut to 16:9")
            .isEqualTo(new ImageDimensions(Recording.BACKDROP_WIDTH, BACKDROP_HEIGHT));
    }

    // A newer artwork replaces a derivation of the older one still waiting, and a job already running takes back
    // what it wrote once it finds its artwork replaced: either way, only the newest artwork keeps a backdrop.
    @Test
    void shouldKeepOnlyTheNewestBackdropWhenTheArtworkIsReplacedBeforeItsDerivationRan() throws IOException {

        // Arrange
        final UUID recordingId = createRecording();
        uploadCover(recordingId, png());
        final UUID newest = uploadCover(recordingId, png());

        // Act
        awaitDerivation(recordingId, SUCCEEDED);
        await().atMost(SETTLE_TIMEOUT).during(STEADY).pollInterval(POLL).until(() -> backdropRows(recordingId) == 1);
        final List<?> listed = listed(recordingId);
        removeCoverAndRecording(recordingId, newest);

        // Assert
        assertThat(listed).as("the backdrop read is the newest artwork's, and there is exactly one").hasSize(1);
    }

    private Map<?, ?> awaitDerivation(final UUID recordingId, final String state) {

        return await().atMost(SETTLE_TIMEOUT)
            .pollInterval(POLL)
            .until(() -> derivation(recordingId), status -> state.equals(status.get(STATE)));
    }

    private Map<?, ?> derivation(final UUID recordingId) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + recordingId + BACKDROP_SEGMENT + DERIVATION_SEGMENT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(Map.class)
            .returnResult()
            .getResponseBody());
    }

    private byte[] backdrop(final UUID recordingId) {

        return Objects.requireNonNull(client.get()
            .uri(PATH
                + recordingId
                + BACKDROP_SEGMENT
                + "/variants/"
                + RecordingArtworkBackdropImageRenditions.VARIANT_640)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(MediaType.parseMediaType("image/webp"))
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private List<?> listed(final UUID recordingId) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + recordingId + BACKDROP_SEGMENT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(List.class)
            .returnResult()
            .getResponseBody());
    }

    // Every backdrop row of the recording, including one no read shows because its artwork is no longer current:
    // a replaced derivation that left its rows behind would leak files the API can never reach.
    private long backdropRows(final UUID recordingId) {

        return JdbcClient.create(dataSource)
            .sql("SELECT count(*) FROM recording_artwork_backdrop_file WHERE owner_id = :ownerId")
            .param("ownerId", recordingId)
            .query(Long.class)
            .single();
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
    // removes what it created; the cover goes first and takes its derived files with it.
    private void removeCoverAndRecording(final UUID recordingId, final UUID coverId) {

        client.delete().uri(PATH + recordingId + ARTWORK + "/" + coverId).exchange().expectStatus().isNoContent();
        client.delete().uri(PATH + recordingId).exchange().expectStatus().isNoContent();
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Backdrop story"))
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
