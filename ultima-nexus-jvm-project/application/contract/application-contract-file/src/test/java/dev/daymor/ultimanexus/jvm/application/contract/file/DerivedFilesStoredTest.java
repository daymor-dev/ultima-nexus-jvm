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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DerivedFilesStored}: what a derivation reported reaches a listener, found by name.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DerivedFilesStoredTest {

    /** The duration the test reports. */
    private static final String SECONDS_TEXT = "12.5";

    /** The owning entity. */
    private static final String ENTITY = "Track";

    /** The derived attachment. */
    private static final String ATTACHMENT = "stream";

    /** The key of the metadata the tests carry. */
    private static final String DURATION = "durationSeconds";

    private static DerivedFilesStored.Stored stored(final String name, final Map<String, String> metadata) {

        return new DerivedFilesStored.Stored(UUID.randomUUID(), name, "audio/mp4", 1, metadata);
    }

    @Test
    void shouldFindTheFirstValueDerivedFileReportedUnderKey() {

        // Arrange
        final DerivedFilesStored event = new DerivedFilesStored(ENTITY, ATTACHMENT, UUID.randomUUID(),
            UUID.randomUUID(), List.of(stored("a.m4a", Map.of()), stored("b.m4a", Map.of(DURATION, SECONDS_TEXT))));

        // Act / Assert
        assertThat(event.metadata(DURATION)).isEqualTo(Optional.of(SECONDS_TEXT));
        assertThat(event.metadata("missing")).isEmpty();
        assertThat(event.isOf(ENTITY, ATTACHMENT)).isTrue();
        assertThat(event.isOf(ENTITY, "audio")).isFalse();
    }

    @Test
    void shouldRefuseMissingComponents() {

        // Act / Assert
        assertThatThrownBy(() -> new DerivedFilesStored(ENTITY, ATTACHMENT, UUID.randomUUID(), UUID.randomUUID(), null))
            .isInstanceOf(NullPointerException.class);
    }
}
