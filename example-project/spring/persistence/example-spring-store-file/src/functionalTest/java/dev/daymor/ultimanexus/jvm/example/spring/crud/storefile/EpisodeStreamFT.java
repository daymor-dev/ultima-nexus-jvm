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

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for audio renditions encoded in the background: an episode's {@code stream}
 * attachment is derived from its {@code audio} by {@link EpisodeStreams}, after the upload is answered.
 *
 * <p>
 * Proves, against a running server, a real PostgreSQL database, the job worker and the host's real ffmpeg, that an
 * uploaded sine wave is answered {@code 201} before any rendition exists, that the derivation's state is readable
 * until it succeeds, that both declared renditions are then served as {@code audio/mp4} whose index precedes the
 * audio data and which answer a ranged read with {@code 206} (what a player does), and that bytes which are not
 * audio fail the derivation for good with a reason an administrator can read, keep the upload in place, and can be
 * retried through the job queue.
 * </p>
 *
 * <p>
 * <strong>Needs ffmpeg.</strong> The one named by {@code ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE}, otherwise
 * {@code ffmpeg} on the {@code PATH}, for both the renderer and the sine wave this test generates. Without it the
 * test is skipped, and the skip names what was looked for.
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
class EpisodeStreamFT {

    /** What the refusal of a non-audio upload says. */
    private static final String NO_AUDIO_REASON = "the bytes hold no audio stream";

    /** The property naming the temporary directory. */
    private static final String TMPDIR = "java.io.tmpdir";

    /** The generated sine wave's file name. */
    private static final String PILOT = "pilot.flac";

    /** The full-quality rendition's variant. */
    private static final String STREAM_VARIANT = "stream.m4a";

    /** The attempts key of a derivation's status. */
    private static final String ATTEMPTS = "attempts";

    /** The MP4 file-type box. */
    private static final String FTYP = "ftyp";

    /** The MP4 index box. */
    private static final String MOOV = "moov";

    /** The MP4 audio data box. */
    private static final String MDAT = "mdat";

    /** Text a client declares as audio. */
    private static final String NOT_AUDIO = "this is not audio\n";

    /** The collection the {@code Episode} entity is exposed at. */
    private static final String COLLECTION = "/api/episodes";

    /** The prefix of one episode's address. */
    private static final String PATH = COLLECTION + "/";

    /** The audio attachment's segment. */
    private static final String AUDIO = "/audio";

    /** The attachment derived in the background's segment. */
    private static final String STREAM_SEGMENT = "/stream";

    /** The path segment the background derivation's state is read at. */
    private static final String DERIVATION_PATH = STREAM_SEGMENT + "/derivation";

    /** The path segment a derived file is read at. */
    private static final String VARIANTS = STREAM_SEGMENT + "/variants/";

    /** The state key of a derivation's status. */
    private static final String STATE = "state";

    /** The state of a derivation whose renditions are stored. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** The state of a derivation that was given up. */
    private static final String FAILED = "FAILED";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The media type of the renditions. */
    private static final MediaType MP4_AUDIO = MediaType.parseMediaType("audio/mp4");

    /** The environment variable naming the ffmpeg the application runs. */
    private static final String EXECUTABLE_VARIABLE = "ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE";

    /** The ffmpeg run when the variable is not set. */
    private static final String ON_PATH = "ffmpeg";

    /** How long ffmpeg may take to generate the sine or to report its version. */
    private static final Duration TOOL_TIMEOUT = Duration.ofSeconds(60);

    /** How long a derivation may take to settle, polled well above the worker's poll interval. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(60);

    /** How often a derivation's state is read while waiting. */
    private static final Duration POLL = Duration.ofMillis(250);

    /** How long the generated sine plays, in seconds. */
    private static final double SINE_SECONDS = 2.0;

    /** How far the reported playing time may be from it. */
    private static final double DURATION_TOLERANCE = 0.1;

    /** The size of an MP4 box header: four bytes of size, four of type. */
    private static final int BOX_HEADER = 8;

    /** The length of an MP4 box type. */
    private static final int BOX_TYPE = 4;

    /** The last byte of the ranged read of the start of a rendition. */
    private static final int RANGE_END = 31;

    /** The byte count of the ranged read. */
    private static final int RANGE_LENGTH = RANGE_END + 1;

    /** The directory the generated sine wave is written in. */
    @TempDir
    private Path directory;

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** What the application kept of the renditions' metadata. */
    @Autowired
    private EpisodeDurations durations;

    /** The processing state the application derived from the lifecycle events. */
    @Autowired
    private EpisodeProcessing processing;

    /** The job queue, through which an administrator retries a failed derivation. */
    @Autowired
    private JobQueuePort jobs;

    @BeforeAll
    static void requireFfmpeg() {

        final String executable = executable();
        final Optional<String> problem = problemWith(executable);
        Assumptions.assumeTrue(problem.isEmpty(),
            () -> "ffmpeg is not available, so the audio renditions were not exercised: " + problem.orElse(""));
    }

    @Test
    void shouldAnswerTheUploadThenServeStreamableRenditionsOnceTheirDerivationSucceeded() throws Exception {

        // Arrange
        final UUID episode = createEpisode();
        final UUID audio = upload(episode, sineWave(), "audio/flac", PILOT);

        // Act
        final Map<?, ?> status = awaitDerivation(episode, SUCCEEDED);
        final byte[] stream = rendition(episode, STREAM_VARIANT);
        final byte[] preview = rendition(episode, "preview.m4a");
        final byte[] start = rangedStart(episode, STREAM_VARIANT);
        final Optional<Double> playing = durations.of(episode);
        final List<String> states = processing.historyOf(episode);
        remove(episode, audio);
        final Optional<String> afterRemoval = processing.stateOf(episode);

        // Assert
        assertThat(afterRemoval).as("removing the audio announces it, and the application forgets the processing")
            .isEmpty();
        assertThat(status.get(ATTEMPTS)).as("the first attempt encoded it, and nothing failed").isEqualTo(1);
        assertThat(boxes(stream)).startsWith(FTYP).contains(MOOV, MDAT);
        assertThat(boxes(stream).indexOf(MOOV)).as("faststart: the index precedes the audio data")
            .isLessThan(boxes(stream).indexOf(MDAT));
        assertThat(boxes(preview).indexOf(MOOV)).isLessThan(boxes(preview).indexOf(MDAT));
        assertThat(preview).as("the mono 48 kbit/s preview is smaller than the stereo 128 kbit/s stream")
            .hasSizeLessThan(stream.length);
        assertThat(start).as("a ranged read answers exactly the bytes asked for").hasSize(RANGE_LENGTH);
        assertThat(playing).as("the playing time the renderer found reaches the application with the stored files")
            .hasValueSatisfying(seconds -> assertThat(seconds).isCloseTo(SINE_SECONDS, within(DURATION_TOLERANCE)));
        assertThat(states).as("an attempt started, then the renditions were stored: nothing failed or was retried")
            .containsExactly(EpisodeProcessing.CONVERTING, EpisodeProcessing.READY);
        assertThat(new String(start, BOX_TYPE, BOX_TYPE, StandardCharsets.US_ASCII)).isEqualTo(FTYP);
    }

    @Test
    void shouldFailTheDerivationForGoodKeepTheUploadAndLetAnAdministratorRetryWhenTheBytesAreNotAudio()
        throws Exception {

        // Arrange
        final UUID episode = createEpisode();
        final UUID audio = upload(episode, NOT_AUDIO.getBytes(StandardCharsets.UTF_8), "audio/mpeg", "fake.mp3");

        // Act
        final Map<?, ?> status = awaitDerivation(episode, FAILED);
        await().atMost(SETTLE_TIMEOUT)
            .pollInterval(POLL)
            .until(() -> processing.stateOf(episode).filter(EpisodeProcessing.FAILED::equals).isPresent());
        final List<String> states = processing.historyOf(episode);
        final Optional<String> why = processing.failureOf(episode);
        final Job failed = jobs.jobs("episode.stream.derive", episode.toString()).getFirst();
        final Job retried = jobs.retry(failed.id()).orElseThrow();
        final Map<?, ?> failedAgain = awaitDerivation(episode, FAILED);
        final byte[] kept = client.get()
            .uri(PATH + episode + AUDIO + "/current")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();
        // The variant is declared and the episode exists but holds no such file: 204, not the 404 of an unknown
        // address.
        client.get().uri(PATH + episode + VARIANTS + STREAM_VARIANT).exchange().expectStatus().isNoContent();
        remove(episode, audio);

        // Assert
        assertThat(status.get(ATTEMPTS)).as("a refused file is not retried by the queue").isEqualTo(1);
        assertThat(String.valueOf(status.get("lastError"))).contains(NO_AUDIO_REASON)
            .doesNotContain(System.getProperty(TMPDIR));
        assertThat(retried).as("the administrator's retry gives the failed job fresh attempts")
            .returns(0, Job::attempts)
            .extracting(Job::state)
            .isIn(JobState.PENDING, JobState.RUNNING);
        assertThat(failedAgain.get(ATTEMPTS)).isEqualTo(1);
        assertThat(states).as("the attempt started and the job was given up, with no retry in between")
            .containsExactly(EpisodeProcessing.CONVERTING, EpisodeProcessing.FAILED);
        assertThat(why).as("the event carries the sanitised reason the status route shows")
            .hasValueSatisfying(
                reason -> assertThat(reason).contains(NO_AUDIO_REASON).doesNotContain(System.getProperty(TMPDIR)));
        assertThat(durations.of(episode)).as("nothing was stored, so nothing was announced").isEmpty();
        assertThat(kept).as("the upload stays stored and current without renditions")
            .isEqualTo(NOT_AUDIO.getBytes(StandardCharsets.UTF_8));
    }

    private Map<?, ?> awaitDerivation(final UUID episode, final String state) {

        return await().atMost(SETTLE_TIMEOUT)
            .pollInterval(POLL)
            .until(() -> derivation(episode), status -> state.equals(status.get(STATE)));
    }

    private Map<?, ?> derivation(final UUID episode) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + episode + DERIVATION_PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(Map.class)
            .returnResult()
            .getResponseBody());
    }

    private byte[] rendition(final UUID episode, final String variant) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + episode + VARIANTS + variant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .contentType(MP4_AUDIO)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private byte[] rangedStart(final UUID episode, final String variant) {

        return Objects.requireNonNull(client.get()
            .uri(PATH + episode + VARIANTS + variant)
            .header("Range", "bytes=0-" + RANGE_END)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PARTIAL_CONTENT)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private UUID upload(final UUID episode, final byte[] bytes, final String contentType, final String filename) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new NamedFile(bytes, filename))
            .filename(filename)
            .contentType(MediaType.parseMediaType(contentType));
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return Objects.requireNonNull(client.post()
            .uri(PATH + episode + AUDIO)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    // The episodes live in a table shared with the other suites of this application, so each test removes what it
    // created; the audio goes first and takes its derived files with it.
    private void remove(final UUID episode, final UUID audio) {

        client.delete().uri(PATH + episode + AUDIO + "/" + audio).exchange().expectStatus().isNoContent();
        client.delete().uri(PATH + episode).exchange().expectStatus().isNoContent();
    }

    private UUID createEpisode() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Pilot"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    // Two seconds of a 440 Hz sine, generated by the same ffmpeg the application runs: no binary fixture is committed.
    private byte[] sineWave() throws IOException, InterruptedException {

        final Path flac = directory.resolve(PILOT);
        final Process process = new ProcessBuilder(executable(), "-nostdin", "-v", "error", "-y", "-f", "lavfi", "-i",
            "sine=frequency=440:sample_rate=44100:duration=2", "-ac", "2", flac.toString()).redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start();

        assertThat(process.waitFor(TOOL_TIMEOUT.toSeconds(), TimeUnit.SECONDS)).as("ffmpeg generates the sine")
            .isTrue();
        assertThat(process.exitValue()).isZero();

        return Files.readAllBytes(flac);
    }

    private static String executable() {

        return Objects.requireNonNullElse(System.getenv(EXECUTABLE_VARIABLE), ON_PATH);
    }

    // Empty when the program starts and reports success, otherwise what went wrong, for the skip message.
    private static Optional<String> problemWith(final String program) {

        try {

            final Process process = new ProcessBuilder(program, "-version").redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();

            return exitProblem(program, process);
        } catch (final IOException failure) {

            return Optional.of(program
                + " cannot be started ("
                + failure.getMessage()
                + "). Install ffmpeg, or set "
                + EXECUTABLE_VARIABLE
                + " to it.");
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();

            return Optional.of(program + " -version was interrupted");
        }
    }

    private static Optional<String> exitProblem(final String program, final Process process)
        throws InterruptedException {

        if (process.waitFor(TOOL_TIMEOUT.toSeconds(), TimeUnit.SECONDS) && process.exitValue() == 0) {

            return Optional.empty();
        }
        process.destroyForcibly();

        return Optional.of(program
            + " -version did not succeed within "
            + TOOL_TIMEOUT
            + ". Set "
            + EXECUTABLE_VARIABLE
            + " to a working ffmpeg.");
    }

    // The top-level boxes of an MP4 file, in file order.
    private static List<String> boxes(final byte[] mp4) {

        final List<String> types = new ArrayList<>();
        final ByteBuffer buffer = ByteBuffer.wrap(mp4);
        int offset = 0;
        long size = BOX_HEADER;

        while (size >= BOX_HEADER && offset + BOX_HEADER <= mp4.length) {

            size = Integer.toUnsignedLong(buffer.getInt(offset));
            types.add(new String(mp4, offset + BOX_TYPE, BOX_TYPE, StandardCharsets.US_ASCII));
            offset += (int) size;
        }

        return types;
    }

    /**
     * A byte-array resource that reports a filename, so the multipart part carries one.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedFile extends ByteArrayResource {

        /** The name the part reports. */
        private final String name;

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes    the file bytes.
         * @param filename the name to report.
         */
        NamedFile(final byte[] bytes, final String filename) {

            super(bytes);
            this.name = filename;
        }

        @Override
        public String getFilename() {

            return name;
        }
    }
}
