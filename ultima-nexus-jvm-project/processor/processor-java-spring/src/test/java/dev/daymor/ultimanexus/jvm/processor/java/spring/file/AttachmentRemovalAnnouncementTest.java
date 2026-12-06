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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the removal announcement of the blocking attachment service.
 *
 * <p>
 * {@code detach} announces the removed file once its rows and the objects no other file uses are gone, so a
 * reaction never starts from a file still there, and a detach that found nothing, or failed part-way, announces
 * nothing. Only {@code detach} announces: a replaced upload is announced by its successor's {@code AttachmentStored}
 * and an owner's files by the owner's own deletion, and announcing them as removals would make a listener undo what
 * a newer upload just started.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentRemovalAnnouncementTest {

    /** The publication of the removal announcement. */
    private static final String ANNOUNCE_REMOVAL = "events.publishEvent(new AttachmentRemoved(";

    /** The header of the generated method detaching a file. */
    private static final String DETACH = "public boolean detach(";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    @Test
    void shouldAnnounceTheRemovedFileOnceItsRowsAndObjectsAreGone() {

        // Arrange / Act
        final String detach = methodBody(service(), DETACH);

        // Assert
        assertThat(detach).contains("events.publishEvent(new AttachmentRemoved(\"Track\", \"artwork\", id, "
            + "removed.getSourceId(), new StoredFile(removed.getId(), removed.getFilename(), "
            + "removed.getContentType(), removed.getSize()), new FileRef(BUCKET, removed.getStorageKey())))");
        assertThat(detach.indexOf(ANNOUNCE_REMOVAL)).as("announced after the objects are deleted")
            .isGreaterThan(detach.indexOf("abandon(id, removed).forEach(fileStoragePort::delete)"))
            .isGreaterThan(detach.indexOf("return false"));
        assertThat(detach.indexOf(ANNOUNCE_REMOVAL)).as("announced once")
            .isEqualTo(detach.lastIndexOf(ANNOUNCE_REMOVAL));
    }

    @Test
    void shouldAnnounceTheChecksumOfFileRemovedFromDeduplicatingAttachment() {

        // Arrange / Act
        final String detach = methodBody(dedupingService(), DETACH);

        // Assert
        assertThat(detach).contains("new StoredFile(removed.getId(), removed.getFilename(), removed.getContentType(), "
            + "removed.getSize(), removed.getContentHash())");
    }

    @Test
    void shouldAnnounceRemovalOnlyWhenFileIsDetached() {

        // Arrange / Act
        final String source = service();

        // Assert
        assertThat(methodBody(source, "public List<FileRef> detachAll(")).doesNotContain(ANNOUNCE_REMOVAL);
        assertThat(methodBody(source, "private List<FileRef> abandon(")).doesNotContain(ANNOUNCE_REMOVAL);
        assertThat(methodBody(source, "private List<FileRef> removeUpload(")).doesNotContain(ANNOUNCE_REMOVAL);
        assertThat(methodBody(source, "public TrackArtworkFileEntity attach(")).doesNotContain(ANNOUNCE_REMOVAL);
    }

    private static String dedupingService() {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackAudio", "audio", "track_audio"),
            FileGeneratorFixtures.audio()).generate().toString();
    }

    private static String service() {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackArtwork", "artwork", "track_artwork"),
            FileGeneratorFixtures.artwork()).generate().toString();
    }

    private static String methodBody(final String source, final String header) {

        final int start = source.indexOf(header);

        if (start < 0) {

            throw new IllegalArgumentException("The generated class declares no " + header);
        }
        return source.substring(start, source.indexOf(METHOD_END, start));
    }
}
