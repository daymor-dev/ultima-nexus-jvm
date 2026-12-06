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
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;

/**
 * Lookups on a parsed OpenAPI document shared by the status-matrix and
 * security-requirement suites.
 *
 * @author Malcolm Rozé
 * @see    FTOpenApiStatusMatrixTest
 * @since  0.9.0
 */
final class OpenApiOperations {

    private OpenApiOperations() {

        // Not instantiable
    }

    static Operation resolve(final OpenAPI openApi, final String key) {

        final int split = key.indexOf(' ');
        final String path = key.substring(split + 1);
        final PathItem pathItem = openApi.getPaths().get(path);

        if (pathItem == null) {

            return null;
        }
        return operationFor(pathItem, key.substring(0, split));
    }

    private static Operation operationFor(final PathItem pathItem, final String method) {

        return switch (method) {

            case "GET" -> pathItem.getGet();
            case "POST" -> pathItem.getPost();
            case "PUT" -> pathItem.getPut();
            case "PATCH" -> pathItem.getPatch();
            case "DELETE" -> pathItem.getDelete();
            default -> null;
        };
    }
}
