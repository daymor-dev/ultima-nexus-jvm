/*
 * Copyright (C) 2026 daymor.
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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the checked-in Kotlin fixtures of an aggregated entity - its client and its aggregate vocabulary - to the
 * generators that produce them.
 *
 * <p>
 * The multiplatform client runtime compiles a copy of the real generator output and sends its aggregate through a
 * mock engine, proving the emitted Kotlin is valid against the runtime and puts the request on the wire the server
 * binds. That proof is worth nothing once the copy drifts, so these compare it with the live generators: the fixture
 * is the generator's output modulo its package and the body type flattened into it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpAggregateFixtureDriftTest {

    /** The package the checked-in fixtures live in. */
    private static final String FIXTURE_PACKAGE = "dev.daymor.ultimanexus.kmp.client.generated";

    /** Where the checked-in fixtures live, relative to any ancestor of the working directory. */
    private static final String FIXTURE_DIRECTORY
        = "kmp/kmp-client/src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/client/generated/";

    /** The package declaration keyword. */
    private static final String PACKAGE_KEYWORD = "package ";

    /** What to do when a fixture no longer matches the generator; the file name is the argument. */
    private static final String REGENERATE_HINT = "regenerate kmp-client's checked-in %s when the template changes";

    /** The system property naming the working directory the fixtures are resolved from. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    @Test
    void shouldMatchTheCheckedInClientSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final KmpClientGenerator generator = new KmpClientGenerator(AggregateFixtures.play(), AggregateFixtures.PLAYS,
            "", AggregateFixtures.aggregated(), ProjectionConfig.disabled(), ClientCapabilities.none());

        final String expected = fixture(generator.fileName())
            .replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE, PACKAGE_KEYWORD + generator.packageName())
            .replace("PlayEntity", AggregateFixtures.PACKAGE + ".PlayEntity");

        assertThat(generator.generate()).as(REGENERATE_HINT, generator.fileName()).isEqualTo(expected);
    }

    @Test
    void shouldMatchTheCheckedInVocabularySoDriftFailsTestsInsteadOfHiding() throws IOException {

        final KmpAggregationGenerator generator
            = KmpAggregationGenerator.of(AggregateFixtures.play(), AggregateFixtures.aggregated()).orElseThrow();

        final String expected = fixture(generator.fileName()).replace(PACKAGE_KEYWORD + FIXTURE_PACKAGE,
            PACKAGE_KEYWORD + generator.packageName());

        assertThat(generator.generate()).as(REGENERATE_HINT, generator.fileName()).isEqualTo(expected);
    }

    private static String fixture(final String fileName) throws IOException {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve(FIXTURE_DIRECTORY + fileName);

            if (Files.exists(candidate)) {

                return Files.readString(candidate, StandardCharsets.UTF_8);
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture " + fileName + " was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }
}
