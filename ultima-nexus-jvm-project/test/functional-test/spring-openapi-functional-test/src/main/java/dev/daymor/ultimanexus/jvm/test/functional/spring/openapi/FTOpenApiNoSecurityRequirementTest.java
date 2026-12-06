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
 * Functional test interface verifying that a secured entity of an application that declares no
 * {@code @ApiSecurity} scheme carries no security requirement in the OpenAPI document.
 *
 * <p>
 * A requirement names a scheme the document defines under {@code components.securitySchemes}; with none
 * declared, a requirement would point at nothing and make the document invalid. The generator mixes this
 * suite in for a secured entity of such an application; the counterpart for an application that declares
 * the scheme is {@link FTOpenApiSecurityRequirementTest}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class OrderFT implements FTOpenApiNoSecurityRequirementTest {
 *
 *     @Override
 *     public String getStatusMatrixTagPath() {
 *
 *         return "/orders";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTOpenApiSecurityRequirementTest
 * @since  0.9.0
 */
public interface FTOpenApiNoSecurityRequirementTest extends FTOpenApiStatusMatrixTest {

    @Test
    @DisplayName("OpenAPI attaches no security requirement to a secured entity's operations when no scheme is declared")
    default void shouldAttachNoSecurityRequirementWhenNoSchemeIsDeclared() {

        final OpenAPI openApi = parseOpenApiStatusSpec();

        final Operation operation = OpenApiOperations.resolve(openApi, GET_TAG_PATH_KEY + getStatusMatrixTagPath());
        assertThat(operation).as(GET_TAG_PATH_LABEL, getStatusMatrixTagPath()).isNotNull();
        assertThat(operation.getSecurity()).as("security requirements").isNullOrEmpty();
    }
}
