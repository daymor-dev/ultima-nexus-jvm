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

import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FileEntityClassGenerator}'s optional content-hash column.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileEntityClassGeneratorTest {

    @Test
    void shouldMapNullableContentHashColumnWhenTheAttachmentDeduplicates() {

        final String source = generate(true);

        assertThat(source).contains("name = \"content_hash\"", "nullable = true", "@Nullable String contentHash",
            "getContentHash()");
    }

    @Test
    void shouldNotMapContentHashColumnWhenTheAttachmentDoesNotDeduplicate() {

        assertThat(generate(false)).doesNotContain("contentHash", "content_hash");
    }

    private static String generate(final boolean contentHash) {

        return new FileEntityClassGenerator(new FileEntityGeneratorConfig("com.example", "Track",
            TypeName.get(UUID.class), "track_file", "proc.Name", new DefaultIdentityMethodBuilder(), contentHash))
            .generate()
            .toString();
    }
}
