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

package dev.daymor.ultimanexus.jvm.test.functional.spring;

import java.util.Map;
import java.util.function.Function;

import org.testcontainers.utility.DockerImageName;

/**
 * Resolves the PostgreSQL image the functional-test containers start.
 *
 * <p>
 * The image defaults to {@value #DEFAULT_IMAGE}. An application whose
 * tests need a PostgreSQL extension (pgvector, PostGIS, ...) selects an
 * image that ships it with the {@value #IMAGE_PROPERTY} system property or,
 * when the property is unset, the {@value #IMAGE_ENVIRONMENT_VARIABLE}
 * environment variable. The resolved image is always declared a compatible
 * substitute for {@code postgres}, so Testcontainers accepts a derived image
 * such as {@code pgvector/pgvector:pg17}.
 * </p>
 *
 * {@snippet lang="kotlin":
 * // build.gradle.kts of the application
 * tasks.named<Test>("functionalTest") {
 *     systemProperty("ultima-nexus.test.postgres.image", "pgvector/pgvector:pg17")
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PostgresContainerTestConfig
 * @see    IsolatedPostgresContainerTestConfig
 * @since  0.9.0
 */
public final class PostgresImage {

    /**
     * Image used when nothing selects another one.
     */
    public static final String DEFAULT_IMAGE = "postgres:alpine";

    /**
     * System property naming the PostgreSQL image.
     */
    public static final String IMAGE_PROPERTY = "ultima-nexus.test.postgres.image";

    /**
     * Environment variable naming the PostgreSQL image, read when the system
     * property is unset.
     */
    public static final String IMAGE_ENVIRONMENT_VARIABLE = "ULTIMA_NEXUS_TEST_POSTGRES_IMAGE";

    /** The image name every selected image is declared a compatible substitute for. */
    private static final String COMPATIBLE_WITH = "postgres";

    private PostgresImage() {

    }

    /**
     * Resolves the image from the system properties and the environment.
     *
     * @return The image, declared compatible with {@code postgres}.
     */
    public static DockerImageName resolve() {

        return resolve(System::getProperty, System.getenv());
    }

    static DockerImageName resolve(final Function<String, String> properties, final Map<String, String> environment) {

        final String name
            = firstNotBlank(properties.apply(IMAGE_PROPERTY), environment.get(IMAGE_ENVIRONMENT_VARIABLE));
        return DockerImageName.parse(name).asCompatibleSubstituteFor(COMPATIBLE_WITH);
    }

    private static String firstNotBlank(final String first, final String second) {

        if (first != null && !first.isBlank()) {

            return first.strip();
        }

        if (second != null && !second.isBlank()) {

            return second.strip();
        }
        return DEFAULT_IMAGE;
    }
}
