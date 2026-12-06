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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.AttachmentPath;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.FileTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.StoragePolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the blocking background derivation {@link DerivationJobGenerator} generates.
 *
 * <p>
 * The assertions pin the order of the handler's steps, because that order is what makes a derivation safe to
 * repeat and to lose a race: the current-upload check before anything, the removal of an earlier attempt's
 * files before deriving, and the check again once the files are recorded.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DerivationJobGeneratorTest {

    /** The statement reading the owner from the job key. */
    private static final String READ_OWNER = "final UUID id = UUID.fromString(job.key())";

    /** The end of a lifecycle announcement. */
    private static final String ATTEMPT_AND_REASON = "job.attempts(), reason))";

    /** The call recording one derived file. */
    private static final String RECORD_DERIVED = "recordCoverBackdrop(writes, id, sourceId, derived)";

    /** The attachment path segment. */
    private static final String SEGMENT = "cover";

    /** The attachment bucket. */
    private static final String BUCKET = "track_cover";

    /** The call removing what an earlier attempt derived. */
    private static final String REMOVE_DERIVED = "removeDerived(id, sourceId)";

    /** Opens the clause that always runs. */
    private static final String FINALLY = "} finally {";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    /** The header of the generated method running a job. */
    private static final String HANDLE = "public void handle(final Job job)";

    /** The check that the job's upload is still the owner's current one. */
    private static final String IS_CURRENT = "isCurrent(id, sourceId)";

    @Test
    void shouldRegisterAsJobHandlerOfItsOwnKind() {

        // Act
        final String source = handler();

        // Assert
        assertThat(source).contains("public class TrackCoverBackdropDerivation implements JobHandler")
            .contains("@Component")
            .contains("public static final String KIND = \"track.coverBackdrop.derive\"");
    }

    @Test
    void shouldLetNewerUploadReplaceWaitingDerivation() {

        // Act
        final String source = handler();

        // Assert
        assertThat(source).contains("JobDefinition.of(KIND).withKeyPolicy(JobKeyPolicy.REPLACE)");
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
    void shouldAnnounceTheStartOfEveryAttemptOnceTheUploadIsKnownToBeCurrentAndFound() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body).contains(
            "announce(DerivationLifecycle.started(\"Track\", \"coverBackdrop\", id, sourceId, job.attempts()))");
        assertThat(body.indexOf("DerivationLifecycle.started")).as("nothing is announced for a replaced upload")
            .isGreaterThan(body.indexOf("source.isEmpty()"))
            .isLessThan(body.indexOf(REMOVE_DERIVED));
    }

    @Test
    void shouldAnnounceRetryAndGiveUpFromTheQueuesOwnCallbacks() {

        // Act
        final String retry = methodBody(handler(), "public void onRetry(");
        final String giveUp = methodBody(handler(), "public void onGiveUp(");

        // Assert
        assertThat(retry).contains(READ_OWNER)
            .contains("announce(DerivationLifecycle.retrying(\"Track\", \"coverBackdrop\", id, sourceId, "
                + ATTEMPT_AND_REASON);
        assertThat(giveUp).contains(
            "announce(DerivationLifecycle.failed(\"Track\", \"coverBackdrop\", id, sourceId, " + ATTEMPT_AND_REASON);
    }

    @Test
    void shouldNeverLetListenerOfTheLifecycleFailTheJob() {

        // Act
        final String body = methodBody(handler(), "private void announce(");

        // Assert
        assertThat(body).contains("DerivationLifecycle.publishQuietly(events::publishEvent, event)");
    }

    @Test
    void shouldReleaseEveryDerivedFileWhateverHappensToTheRecording() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body).contains(FINALLY).contains("DerivedFiles.releaseQuietly(files)");
        assertThat(body.indexOf(FINALLY)).isGreaterThan(body.indexOf(RECORD_DERIVED));
    }

    @Test
    void shouldNeverHoldSourceOrDerivedFileWholeInMemory() {

        // Act
        final String source = handler();

        // Assert
        assertThat(source).doesNotContain("readAllBytes")
            .doesNotContain("toByteArray")
            .doesNotContain("ofBytes")
            .doesNotContain("ByteArrayOutputStream");
    }

    @Test
    void shouldAnnounceTheStoredFilesWithTheirMetadataOnlyWhileTheUploadIsCurrent() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body)
            .contains("announced.add(new DerivedFilesStored.Stored(row.getId(), derived.name(), "
                + "derived.contentType(), derived.size(), derived.metadata()))")
            .contains(
                "events.publishEvent(new DerivedFilesStored(\"Track\", \"coverBackdrop\", id, sourceId, announced))");
        assertThat(body.indexOf("events.publishEvent")).as("only once the files are known to be current")
            .isGreaterThan(body.lastIndexOf(IS_CURRENT));
    }

    @Test
    void shouldCompleteWithoutDerivingWhenTheUploadIsNoLongerCurrent() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body.indexOf(IS_CURRENT)).as("nothing is read or written for an upload a newer one replaced")
            .isNotNegative()
            .isLessThan(body.indexOf("fileRepository.findByOwnerIdAndSourceId(id, sourceId)"))
            .isLessThan(body.indexOf(REMOVE_DERIVED));
    }

    @Test
    void shouldRemoveAnEarlierAttemptsFilesBeforeDeriving() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body.indexOf(REMOVE_DERIVED)).as("a retried job never leaves two sets of files")
            .isLessThan(body.indexOf("derive(source.get())"))
            .isLessThan(body.indexOf(RECORD_DERIVED));
    }

    @Test
    void shouldTakeBackWhatItWroteWhenTheUploadStoppedBeingCurrent() {

        // Act
        final String body = methodBody(handler(), HANDLE);

        // Assert
        assertThat(body.lastIndexOf(IS_CURRENT)).as("checked again once the files are recorded")
            .isGreaterThan(body.indexOf(RECORD_DERIVED));
        assertThat(body).contains("writes.undoSteps().forEach(Runnable::run)").contains("throw exception");
    }

    @Test
    void shouldReadTheCurrentUploadWithoutLocking() {

        // Act
        final String body = methodBody(handler(), "private boolean isCurrent(");

        // Assert
        assertThat(body).contains("return fileRepository.findCurrentSourceId(id).filter(sourceId::equals).isPresent()");
    }

    @Test
    void shouldFailTheJobForGoodWhenTheDerivationRefusesTheSource() {

        // Act
        final String body = methodBody(handler(), "private List<DerivedFile> derive(");

        // Assert
        assertThat(body).contains("catch (final UnsupportedFileTypeException | IllegalArgumentException refused)")
            .contains("throw new NonRetryableJobException(")
            .as("the refusal's own reason reaches the job's last error, not only the file name")
            .contains("JobFailures.describe(refused)")
            .contains("() -> fileStoragePort.retrieve(object).content()");
    }

    @Test
    void shouldStoreAndRecordEachFileLikeTheUploadDoes() {

        // Act
        final String body = methodBody(handler(), "private TrackCoverBackdropFileEntity recordCoverBackdrop(");

        // Assert
        assertThat(body).contains("writes.store(fileStoragePort, COVER_BACKDROP_BUCKET, derived.asUpload())")
            .contains("coverBackdropRepository.save(new TrackCoverBackdropFileEntity(id, sourceId, key");
    }

    @ParameterizedTest
    @MethodSource("ownerIdTypes")
    void shouldReadTheOwnerBackFromTheJobKeyWhateverItsIdType(final TypeName ownerIdType, final String expected) {

        // Act
        final String body = methodBody(handler(ownerIdType), HANDLE);

        // Assert
        assertThat(body).contains(expected).contains("final UUID sourceId = UUID.fromString(job.payload())");
    }

    private static List<Object[]> ownerIdTypes() {

        return List.of(new Object[] {
            TypeName.get(UUID.class), READ_OWNER
        }, new Object[] {
            ClassName.get(Long.class), "final Long id = Long.valueOf(job.key())"
        }, new Object[] {
            ClassName.get(Integer.class), "final Integer id = Integer.valueOf(job.key())"
        }, new Object[] {
            ClassName.get(String.class), "final String id = job.key()"
        });
    }

    private static String handler() {

        return handler(TypeName.get(UUID.class));
    }

    private static String handler(final TypeName ownerIdType) {

        final FileControllerGeneratorConfig uuidOwned = FileGeneratorFixtures.config("TrackCover", SEGMENT, BUCKET);
        final FileControllerGeneratorConfig config = new FileControllerGeneratorConfig(uuidOwned.packageName(),
            uuidOwned.entitySimpleName(), new AttachmentPath("Track", "/api/tracks", SEGMENT),
            RowScope.open(ownerIdType), new StoragePolicy(BUCKET, FileDisposition.AUTO, List.of("image/png"), 1024L),
            new FileTypes(uuidOwned.fileEntityType(), uuidOwned.fileRepositoryType()), uuidOwned.processorName());

        return new DerivationJobGenerator(config, FileGeneratorFixtures.backdropDerivation()).generate().toString();
    }

    private static String methodBody(final String source, final String header) {

        final int start = source.indexOf(header);

        if (start < 0) {

            throw new IllegalArgumentException("The generated class declares no " + header);
        }
        return source.substring(start, source.indexOf(METHOD_END, start));
    }
}
