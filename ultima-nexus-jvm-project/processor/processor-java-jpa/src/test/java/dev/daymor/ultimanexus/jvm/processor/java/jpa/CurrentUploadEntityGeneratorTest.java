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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.UUID;

import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CurrentUploadEntityGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CurrentUploadEntityGeneratorTest {

    @Test
    void shouldMapCurrentUploadTableKeyedByOwner() {

        final String source = new CurrentUploadEntityGenerator("com.example", "RecordingArtwork",
            TypeName.get(UUID.class), "recording_artwork_current", "proc.Name").generate().toString();

        assertThat(source).contains("public class RecordingArtworkCurrentUploadEntity", "@Entity",
            "name = \"recording_artwork_current\"", "@Id", "name = \"owner_id\"", "private UUID ownerId;",
            "name = \"source_id\"", "private UUID sourceId;", "protected RecordingArtworkCurrentUploadEntity()");
    }
}
