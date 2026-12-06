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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for background derivation on the reactive stack: the {@code ReactiveJobHandler}
 * {@link ReactiveDerivationJobGenerator} generates, and the upload side of the reactive attachment service
 * that schedules it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveDerivationJobGeneratorTest {

    /** The attachment type stem the fixtures name. */
    private static final String STEM = "TrackCover";

    /** The attachment path segment. */
    private static final String SEGMENT = "cover";

    /** The generated method staging and deriving the source. */
    private static final String DERIVE = "private Mono<List<DerivedFile>> derive(";

    /** The reactive scope that always cleans up. */
    private static final String USING_WHEN = "Mono.usingWhen(";

    /** The generated method recording the derived files. */
    private static final String RECORD = "private Mono<Void> record(";

    /** The announcement of the stored files. */
    private static final String PUBLISH = "events.publishEvent";

    /** The check that the upload is still current. */
    private static final String IS_CURRENT = "isCurrent(id, sourceId)";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    /** The header of the generated method running a job. */
    private static final String HANDLE = "public Flow.Publisher<Void> handle(final Job job)";

    /** The removal of what an earlier attempt recorded. */
    private static final String REMOVE_EARLIER = "removeRows(TrackCoverBackdropFileEntity.class, COVER_BACKDROP_BUCKET";

    /** The step scheduling the backdrop's derivation from the reactive write chain. */
    private static final String ENQUEUE
        = "ReactorFlow.toMono(jobQueue.enqueue(JobRequest.of(TrackCoverBackdropDerivation.KIND, id.toString(), "
            + "sourceId.toString())))";

    @Test
    void shouldRegisterAsReactiveJobHandlerReplacingWaitingJobs() {

        // Act
        final String source = handler();

        // Assert
        assertThat(source).contains("public class TrackCoverBackdropDerivation implements ReactiveJobHandler")
            .contains("public static final String KIND = \"track.coverBackdrop.derive\"")
            .contains("JobDefinition.of(KIND).withKeyPolicy(JobKeyPolicy.REPLACE)");
    }

    @Test
    void shouldTuneItsJobDefinitionFromConfigurationWithTheDefaultsUnchangedWhenNothingIsConfigured() {

        // Act
        final String source = handler();

        // Assert
        assertThat(source).contains("final ObjectProvider<JobDefinitionTuning> tuning");
        assertThat(methodBody(source, "public JobDefinition definition()")).contains(
            "return tuning.getIfAvailable(() -> JobDefinitionTuning.NONE).tune(JobDefinition.of(KIND).withKeyPolicy("
                + "JobKeyPolicy.REPLACE))");
    }

    @Test
    void shouldStageTheSourceOnDiskChunkByChunkAndNeverCollectItInMemory() {

        // Act
        final String source = handler();
        final String body = methodBody(source, DERIVE);

        // Assert
        assertThat(source).doesNotContain("ByteArrayOutputStream").doesNotContain("toByteArray");
        assertThat(body).contains(USING_WHEN)
            .contains("StagedUpload.begin(source.getFilename(), source.getContentType(), source.getSize())")
            .contains(".doOnNext(staged::write)")
            .contains("staged::finish")
            .contains("Mono.fromRunnable(staged::close)")
            .contains("DerivedFiles.distinctOrRelease(coverBackdropDerivation.derive(upload))");
    }

    @Test
    void shouldAnnounceTheStartOfEveryAttemptOnceTheUploadIsKnownToBeCurrentAndFound() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body).contains(".doOnNext(source -> announce(DerivationLifecycle.started(\"Track\", "
            + "\"coverBackdrop\", id, sourceId, job.attempts())))");
        assertThat(body.indexOf("DerivationLifecycle.started")).as("nothing is announced for a replaced upload")
            .isGreaterThan(body.indexOf(IS_CURRENT))
            .isLessThan(body.indexOf(REMOVE_EARLIER));
    }

    @Test
    void shouldAnnounceRetryAndGiveUpFromTheQueuesOwnCallbacks() {

        // Act
        final String retry = methodBody(handler(), "public Flow.Publisher<Void> onRetry(");
        final String giveUp = methodBody(handler(), "public Flow.Publisher<Void> onGiveUp(");

        // Assert
        assertThat(retry).contains("return ReactorFlow.toFlow(Mono.<Void>fromRunnable(() -> announce("
            + "DerivationLifecycle.retrying(\"Track\", \"coverBackdrop\", id, sourceId, job.attempts(), reason))))");
        assertThat(giveUp).contains(
            "DerivationLifecycle.failed(\"Track\", \"coverBackdrop\", id, sourceId, " + "job.attempts(), reason)");
    }

    @Test
    void shouldNeverLetListenerOfTheLifecycleFailTheJob() {

        // Act
        final String body = methodBody(handler(), "private void announce(");

        // Assert
        assertThat(body).contains("DerivationLifecycle.publishQuietly(events::publishEvent, event)");
    }

    @Test
    void shouldReleaseTheDerivedFilesWhenRecordingEndsHoweverItEnds() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body).contains(USING_WHEN).contains("DerivedFiles.releaseQuietly(files)");
    }

    @Test
    void shouldAnnounceTheStoredFilesWithTheirMetadataOnlyWhileTheUploadIsCurrent() {

        // Act
        final String body = methodBody(handler(), RECORD);

        // Assert
        assertThat(body)
            .contains("new DerivedFilesStored.Stored(row.getId(), file.name(), file.contentType(), "
                + "file.size(), file.metadata())")
            .contains(
                "events.publishEvent(new DerivedFilesStored(\"Track\", \"coverBackdrop\", id, sourceId, announced))");
        assertThat(body.indexOf(PUBLISH)).isGreaterThan(body.indexOf(IS_CURRENT));
    }

    @Test
    void shouldCheckTheCurrentUploadThenRemoveAnEarlierAttemptBeforeDeriving() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body.indexOf(IS_CURRENT)).as("nothing is done for a replaced upload")
            .isNotNegative()
            .isLessThan(body.indexOf(REMOVE_EARLIER));
        assertThat(body.indexOf(REMOVE_EARLIER)).as("a retried job never leaves two sets of files")
            .isLessThan(body.indexOf("Mono.defer(() -> derive(source))"));
    }

    @Test
    void shouldReadTheCurrentUploadInOneUnlockedStatement() {

        // Act
        final String body = methodBody(handler(), "private Mono<Boolean> isCurrent(");

        // Assert
        assertThat(body).contains("SELECT source_id FROM track_cover_current WHERE owner_id = :ownerId\"")
            .doesNotContain("FOR UPDATE")
            .contains(".map(sourceId::equals)")
            .contains(".defaultIfEmpty(false)");
    }

    @Test
    void shouldDeriveOnTheBoundedPoolAndFailRefusalsForGood() {

        // Act
        final String body = methodBody(handler(), DERIVE);

        // Assert
        assertThat(body.indexOf(".publishOn(Schedulers.boundedElastic())"))
            .as("a derivation is blocking CPU work and never runs on an event loop")
            .isNotNegative()
            .isLessThan(body.indexOf("coverBackdropDerivation.derive("));
        assertThat(body).contains(".onErrorMap(TrackCoverBackdropDerivation::isRefusal")
            .contains("new NonRetryableJobException(")
            .as("the refusal's own reason reaches the job's last error, not only the file name")
            .contains("JobFailures.describe(refused)");
    }

    @Test
    void shouldTakeBackWhatItWroteOnFailureOrWhenTheUploadStoppedBeingCurrent() {

        // Act
        final String body = methodBody(handler(), RECORD);

        // Assert
        assertThat(body.indexOf(".onErrorResume(failure -> undo(log, failure))")).isLessThan(body.indexOf(IS_CURRENT));
        assertThat(body).contains("if (current) {").contains("log.rowsNewestFirst()");
    }

    @Test
    void shouldLeaveTheBackgroundDerivationOutOfTheUploadPipeline() {

        // Act
        final String source = coverService();

        // Assert
        assertThat(source).as("nothing reads the upload before storing, so it keeps streaming")
            .doesNotContain("examine(")
            .doesNotContain("coverBackdropDerivation")
            .contains("final ReactiveJobQueuePort jobQueue");
    }

    @Test
    void shouldEnqueueTheDerivationAfterTheStoredFileIsAnnounced() {

        // Act
        final String write = methodBody(coverService(), "Mono<TrackCoverFileEntity> write(");
        final String writeIfEmpty = methodBody(coverService(), "Mono<TrackCoverFileEntity> writeIfEmpty(");

        // Assert
        assertThat(write.indexOf(ENQUEUE)).isGreaterThan(write.indexOf(PUBLISH));
        assertThat(writeIfEmpty.indexOf(ENQUEUE)).as("a lost claim completes empty before this step")
            .isGreaterThan(writeIfEmpty.indexOf("takeBack(log)"));
    }

    @Test
    void shouldReportTheNewestDerivationFromTheReactiveQueue() {

        // Act
        final String source = new ReactiveFileSubResourceControllerGenerator(
            ReactiveFileFixtures.config(ReactiveFileFixtures.BACKDROP_STEM, "coverBackdrop"),
            ReactiveFileFixtures.backdrop()).generate().toString();

        // Assert
        assertThat(source).contains("@GetMapping(\"/derivation\")")
            .contains("public Mono<JobStatus> derivation(@PathVariable UUID id)")
            .contains("ReactorFlow.toFlux(jobQueue.jobs(TrackCoverBackdropDerivation.KIND, id.toString()))")
            .contains(".switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND)))");
    }

    private static String handler() {

        return new ReactiveDerivationJobGenerator(ReactiveFileFixtures.config(STEM, SEGMENT),
            ReactiveFileFixtures.cover(), ReactiveFileFixtures.backdropDerivation()).generate().toString();
    }

    private static String coverService() {

        return new ReactiveFileAttachmentsGenerator(ReactiveFileFixtures.config(STEM, SEGMENT),
            ReactiveFileFixtures.cover()).generate().toString();
    }

    private static String methodBody(final String source, final String header) {

        final int start = source.indexOf(header);

        if (start < 0) {

            throw new IllegalArgumentException("The generated class declares no " + header);
        }
        return source.substring(start, source.indexOf(METHOD_END, start));
    }
}
