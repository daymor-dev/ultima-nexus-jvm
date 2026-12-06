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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AttachmentRemoved}: a removal names its attachment and refuses a missing component.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentRemovedTest {

    /** The owning entity. */
    private static final String ENTITY = "Track";

    /** The attachment the file was removed from. */
    private static final String ATTACHMENT = "audio";

    /** The removed file's length in bytes. */
    private static final long SIZE = 3L;

    private static StoredFile file() {

        return new StoredFile(UUID.randomUUID(), "take.flac", "audio/flac", SIZE, null, null);
    }

    private static FileRef object() {

        return new FileRef("track_audio", UUID.randomUUID() + "_take.flac");
    }

    @Test
    void shouldTellWhichAttachmentTheFileWasRemovedFrom() {

        // Arrange
        final AttachmentRemoved removed
            = new AttachmentRemoved(ENTITY, ATTACHMENT, UUID.randomUUID(), UUID.randomUUID(), file(), object());

        // Act / Assert
        assertThat(removed.isOf(ENTITY, ATTACHMENT)).isTrue();
        assertThat(removed.isOf(ENTITY, "artwork")).isFalse();
        assertThat(removed.isOf("Episode", ATTACHMENT)).isFalse();
    }

    @Test
    void shouldRefuseMissingComponents() {

        // Arrange
        final UUID owner = UUID.randomUUID();
        final UUID upload = UUID.randomUUID();

        // Act / Assert
        assertThatThrownBy(() -> new AttachmentRemoved(null, ATTACHMENT, owner, upload, file(), object()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AttachmentRemoved(ENTITY, null, owner, upload, file(), object()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AttachmentRemoved(ENTITY, ATTACHMENT, null, upload, file(), object()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AttachmentRemoved(ENTITY, ATTACHMENT, owner, null, file(), object()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AttachmentRemoved(ENTITY, ATTACHMENT, owner, upload, null, object()))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AttachmentRemoved(ENTITY, ATTACHMENT, owner, upload, file(), null))
            .isInstanceOf(NullPointerException.class);
    }
}
