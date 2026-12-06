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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying that a secured entity's operations
 * carry a security requirement in the OpenAPI document.
 *
 * <p>
 * The generator mixes this suite in only for a secured entity of an application that declares
 * {@code @ApiSecurity}: the per-operation requirement names a scheme the document defines, so without
 * the declaration there is nothing to refer to, and the entity gets {@link FTOpenApiNoSecurityRequirementTest}
 * instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTOpenApiStatusMatrixTest
 * @since  0.9.0
 */
public interface FTOpenApiSecurityRequirementTest extends FTOpenApiStatusMatrixTest {

    @Test
    @DisplayName("OpenAPI attaches a security requirement on a secured entity's operations")
    default void shouldAttachSecurityRequirementWhenSecured() {

        final OpenAPI openApi = parseOpenApiStatusSpec();

        final Operation operation = OpenApiOperations.resolve(openApi, GET_TAG_PATH_KEY + getStatusMatrixTagPath());
        assertThat(operation).as(GET_TAG_PATH_LABEL, getStatusMatrixTagPath()).isNotNull();
        assertThat(operation.getSecurity()).as("security requirements").isNotNull().isNotEmpty();
    }
}
