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
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import org.jspecify.annotations.Nullable;

/**
 * Parses the OpenAPI document an application serves into its model.
 *
 * <p>
 * Functional tests read the served document through this rather than through
 * the parser directly, so an application's test classpath never has to carry
 * the parser, or keep it from bringing a second copy of the OpenAPI model
 * classes next to the ones springdoc serves.
 * </p>
 *
 * {@snippet :
 *
 * String body = client.get().uri("/v3/api-docs").exchange().expectBody(String.class).returnResult().getResponseBody();
 *
 * OpenAPI openApi = OpenApiSpecs.parse(body);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class OpenApiSpecs {

    private OpenApiSpecs() {

        // Not instantiable
    }

    /**
     * Parses a served OpenAPI 3 document.
     *
     * @param  document       The document as served, in JSON or YAML.
     * @return                The parsed model.
     * @throws AssertionError When the document is missing or does not parse,
     *                        with the parser's messages, so the failing test
     *                        says why instead of failing later on a
     *                        {@code null} model.
     */
    public static OpenAPI parse(final @Nullable String document) {

        final SwaggerParseResult result = new OpenAPIV3Parser().readContents(document);
        final OpenAPI openApi = result.getOpenAPI();

        if (openApi == null) {

            throw new AssertionError("The served OpenAPI document does not parse: " + result.getMessages());
        }
        return openApi;
    }
}
