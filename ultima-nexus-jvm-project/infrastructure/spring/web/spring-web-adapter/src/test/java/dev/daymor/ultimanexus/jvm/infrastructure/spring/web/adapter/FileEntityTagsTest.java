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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FileEntityTags}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileEntityTagsTest {

    /** The stored file the probes resolve to. */
    private static final UUID FILE = UUID.fromString("5f1c2d3e-0000-4000-8000-000000000001");

    /** Another stored file, the one a client held before a replacement. */
    private static final UUID REPLACED = UUID.fromString("5f1c2d3e-0000-4000-8000-000000000002");

    @Test
    void shouldQuoteTheFileIdentifierAsStrongTag() {

        assertThat(FileEntityTags.of(FILE)).isEqualTo("\"5f1c2d3e-0000-4000-8000-000000000001\"");
    }

    @Test
    void shouldMatchTheTagOfTheFileTheClientHolds() {

        assertThat(List.of(FileEntityTags.matches(FileEntityTags.of(FILE), FILE),
            FileEntityTags.matches("W/" + FileEntityTags.of(FILE), FILE),
            FileEntityTags.matches(FileEntityTags.of(REPLACED) + ", " + FileEntityTags.of(FILE), FILE),
            FileEntityTags.matches("*", FILE))).as("strong, weak, listed and wildcard tags all name the current file")
            .containsOnly(true);
    }

    @Test
    void shouldNotMatchOnceTheAttachmentWasReplaced() {

        assertThat(List.of(FileEntityTags.matches(FileEntityTags.of(REPLACED), FILE),
            FileEntityTags.matches(null, FILE), FileEntityTags.matches(" ", FILE)))
            .as("a replaced file, and a client holding nothing, get the current file")
            .containsOnly(false);
    }
}
