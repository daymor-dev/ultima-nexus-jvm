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

package dev.daymor.ultimanexus.jvm.test.functional.spring.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying the OpenAPI spec is served
 * and parses cleanly.
 *
 * <p>
 * Provides default tests covering:
 * </p>
 * <ul>
 * <li>The spec endpoint returns 200 with a JSON body.</li>
 * <li>{@link OpenApiSpecs#parse(String)} parses the body into a non-null {@link OpenAPI} document with at
 * least one path and one schema.</li>
 * <li>The {@code info} block carries a non-blank title and
 * version.</li>
 * </ul>
 *
 * <p>
 * Concrete applications that want to assert specific paths,
 * schemas, or {@code @ApiInfo} overrides should add their own
 * tests on top of this interface; the default suite only
 * validates the spec is reachable and well-formed.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyOpenApiFT implements FTOpenApiSpecTest {
 *
 *     @Override
 *     public String getOpenApiSpecPath() {
 *
 *         return "/v3/api-docs";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTOpenApiSpecTest extends FTTestBase {

    /**
     * Returns the path springdoc serves the OpenAPI JSON spec on
     * (commonly {@code "/v3/api-docs"}).
     *
     * @return The path to the OpenAPI spec endpoint.
     */
    String getOpenApiSpecPath();

    /**
     * Fetches {@link #getOpenApiSpecPath()} and parses the response
     * body into a typed {@link OpenAPI} document.
     *
     * <p>
     * Concrete classes own the parser dependency and the
     * implementation — typically a one-liner that pipes the spec body
     * through {@code io.swagger.v3.parser.OpenAPIV3Parser}.
     * </p>
     *
     * @return The parsed {@link OpenAPI} document, never null.
     */
    OpenAPI parseOpenApiSpec();

    @Test
    @DisplayName("OpenAPI spec endpoint returns 200")
    default void shouldServeOpenApiSpec() {

        requestClient().get().uri(getOpenApiSpecPath()).exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("OpenAPI spec parses with at least one path and one schema")
    default void shouldParseOpenApiSpecWithPathsAndSchemas() {

        // Act
        final OpenAPI openApi = parseOpenApiSpec();

        // Assert
        assertThat(openApi.getPaths()).as("OpenAPI paths").isNotNull().isNotEmpty();
        assertThat(openApi.getComponents()).as("OpenAPI components").isNotNull();
        assertThat(openApi.getComponents().getSchemas()).as("OpenAPI components.schemas").isNotNull().isNotEmpty();
    }

    @Test
    @DisplayName("OpenAPI info block carries non-blank title and version")
    default void shouldExposeNonBlankTitleAndVersionInInfo() {

        // Act
        final OpenAPI openApi = parseOpenApiSpec();

        // Assert
        assertThat(openApi.getInfo()).as("OpenAPI info").isNotNull();
        assertThat(openApi.getInfo().getTitle()).as("OpenAPI info.title").isNotBlank();
        assertThat(openApi.getInfo().getVersion()).as("OpenAPI info.version").isNotBlank();
    }
}
