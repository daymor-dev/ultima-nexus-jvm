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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the places the processors emit native SQL into a generated Spring Data JPA repository.
 *
 * <p>
 * Hibernate's tenant filter never reaches native SQL, so each emitter must confine its statements itself or reach only
 * tables no tenant owns. The scan lists every processor source that emits a native query; a new one fails here until it
 * is reviewed for tenant confinement and added with the reason it is confined.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NativeQueryEmittersTest {

    /** The processor modules' parent directory, relative to this module's root. */
    private static final Path PROCESSORS = Path.of("..");

    /** The marker of an emitted native query. */
    private static final String NATIVE_QUERY = "nativeQuery";

    /** Each reviewed emitter, by file name, with the reason its statements stay inside the tenant. */
    private static final Map<String, String> REVIEWED = Map.of("RepositoryClassGenerator.java",
        "binds the current tenant on every statement of a row-level tenant-scoped entity", "CurrentUploadQueries.java",
        "reaches attachment tables keyed by an owner that each route first reads through its confined by-id read");

    @Test
    void shouldEmitNativeQueriesOnlyFromEmittersReviewedForTenantConfinement() throws IOException {

        // Arrange
        final Path root = PROCESSORS.toAbsolutePath().normalize();
        assertThat(root.resolve("processor-java-spring/src/main/java")).as("the scan reads the processor sources")
            .isDirectory();

        // Act
        final List<String> emitters = emittersUnder(root);

        // Assert
        assertThat(emitters).as("a new native query emitter must be reviewed for tenant confinement")
            .containsExactlyInAnyOrderElementsOf(REVIEWED.keySet());
    }

    private static List<String> emittersUnder(final Path root) throws IOException {

        try (Stream<Path> files = Files.walk(root)) {

            return files.filter(file -> file.toString().endsWith(".java"))
                .filter(file -> file.toString().contains("/src/main/java/"))
                .filter(NativeQueryEmittersTest::emitsNativeQuery)
                .map(file -> file.getFileName().toString())
                .distinct()
                .toList();
        }
    }

    private static boolean emitsNativeQuery(final Path file) {

        try {

            return Files.readString(file).contains('"' + NATIVE_QUERY + '"');
        } catch (final IOException exception) {

            throw new IllegalStateException("Cannot read " + file, exception);
        }
    }
}
