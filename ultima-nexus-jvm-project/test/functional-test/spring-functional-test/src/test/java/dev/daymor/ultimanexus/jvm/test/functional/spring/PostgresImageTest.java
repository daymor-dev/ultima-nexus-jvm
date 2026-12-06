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

import org.junit.jupiter.api.Test;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;

class PostgresImageTest {

    /** An image derived from postgres. */
    private static final String PGVECTOR = "pgvector/pgvector:pg17";

    /** Another derived image. */
    private static final String POSTGIS = "postgis/postgis:17-3.5";

    /** The image every derived one must be compatible with. */
    private static final DockerImageName POSTGRES = DockerImageName.parse("postgres");

    @Test
    void shouldUsePostgresAlpineWhenNothingIsConfigured() {

        final DockerImageName image = PostgresImage.resolve(key -> null, Map.of());

        assertThat(image.asCanonicalNameString()).isEqualTo("postgres:alpine");
    }

    @Test
    void shouldUseTheSystemPropertyWhenItIsSet() {

        final DockerImageName image = PostgresImage.resolve(key -> PGVECTOR, Map.of());

        assertThat(image.asCanonicalNameString()).isEqualTo(PGVECTOR);
    }

    @Test
    void shouldUseTheEnvironmentVariableWhenThePropertyIsBlank() {

        final DockerImageName image
            = PostgresImage.resolve(key -> " ", Map.of(PostgresImage.IMAGE_ENVIRONMENT_VARIABLE, POSTGIS));

        assertThat(image.asCanonicalNameString()).isEqualTo(POSTGIS);
    }

    @Test
    void shouldPreferTheSystemPropertyOverTheEnvironmentVariable() {

        final DockerImageName image
            = PostgresImage.resolve(key -> PGVECTOR, Map.of(PostgresImage.IMAGE_ENVIRONMENT_VARIABLE, "other/image:1"));

        assertThat(image.asCanonicalNameString()).isEqualTo(PGVECTOR);
    }

    @Test
    void shouldDeclareTheImageCompatibleWithPostgresWhenTheImageIsDerived() {

        final DockerImageName image = PostgresImage.resolve(key -> PGVECTOR, Map.of());

        image.assertCompatibleWith(POSTGRES);
    }
}
