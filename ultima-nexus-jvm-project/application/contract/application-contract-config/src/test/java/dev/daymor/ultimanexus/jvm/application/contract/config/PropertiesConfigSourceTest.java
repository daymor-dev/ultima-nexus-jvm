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

package dev.daymor.ultimanexus.jvm.application.contract.config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PropertiesConfigSource}, covering reads from a file,
 * a stream, and an in-memory map, and the failure raised for an unreadable
 * file.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PropertiesConfigSourceTest {

    /** The configuration key under test. */
    private static final String KEY = "ultima-nexus.http.services.billing.base-url";

    /** The configured value. */
    private static final String VALUE = "https://billing.internal";

    /** A properties document setting the key. */
    private static final String DOCUMENT = KEY + '=' + VALUE;

    /** The name of a file that does not exist. */
    private static final String MISSING_FILE = "absent.properties";

    /** A temporary directory for the file-based cases. */
    @TempDir
    private Path directory;

    @Test
    void shouldReadTheValueWhenTheKeyIsInTheFile() throws IOException {

        final Path file = directory.resolve("application.properties");
        Files.writeString(file, DOCUMENT);

        assertThat(PropertiesConfigSource.ofFile(file).get(KEY)).contains(VALUE);
    }

    @Test
    void shouldReadTheValueWhenTheKeyIsInTheStream() {

        final ByteArrayInputStream stream = new ByteArrayInputStream(DOCUMENT.getBytes(StandardCharsets.UTF_8));

        assertThat(PropertiesConfigSource.ofStream(stream).get(KEY)).contains(VALUE);
    }

    @Test
    void shouldReadTheValueWhenTheEntriesAreSuppliedDirectly() {

        assertThat(new PropertiesConfigSource(Map.of(KEY, VALUE)).get(KEY)).contains(VALUE);
    }

    @Test
    void shouldReportNothingWhenTheKeyIsAbsent() {

        assertThat(new PropertiesConfigSource(Map.of()).get(KEY)).isEmpty();
    }

    @Test
    void shouldFailNamingTheKeyWhenRequiredValueIsAbsent() {

        final ConfigSourcePort source = new PropertiesConfigSource(Map.of());

        assertThatThrownBy(() -> source.require(KEY)).isInstanceOf(MissingConfigurationException.class)
            .hasMessageContaining(KEY)
            .extracting(exception -> ((MissingConfigurationException) exception).getKey())
            .isEqualTo(KEY);
    }

    @Test
    void shouldFailNamingTheFileWhenItCannotBeRead() {

        final Path missing = directory.resolve(MISSING_FILE);

        assertThatThrownBy(() -> PropertiesConfigSource.ofFile(missing)).isInstanceOf(UncheckedIOException.class)
            .hasMessageContaining(MISSING_FILE);
    }
}
