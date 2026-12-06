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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;

/**
 * The application-wide OpenAPI declarations that drive the generated
 * controller — the {@code @ApiSecurity} scheme set and the {@code @ApiInfo}
 * block.
 *
 * <p>
 * The two are always resolved from the same {@code @GenerateApplication}
 * class and always consumed together by the OpenAPI weave, so they travel
 * as one value rather than two parallel components. Both default to their
 * disabled forms on the standalone {@code @GenerateStack} path, where no
 * application class supplies them.
 * </p>
 *
 * {@snippet :
 *
 * OpenApiOptions openApi = OpenApiOptions.disabled();
 * }
 *
 * @param  apiSecurity the resolved application-wide OpenAPI security
 *                     declaration.
 * @param  apiInfo     the resolved application-wide {@code @ApiInfo} block.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record OpenApiOptions(ApiSecurityConfig apiSecurity, ApiInfoConfig apiInfo) {

    /** The shared disabled options returned by {@link #disabled()}. */
    private static final OpenApiOptions DISABLED
        = new OpenApiOptions(ApiSecurityConfig.disabled(), ApiInfoConfig.disabled());

    /**
     * Canonical constructor performing null-validation.
     *
     * @param apiSecurity the resolved API security.
     * @param apiInfo     the resolved API info block.
     */
    public OpenApiOptions {

        Objects.requireNonNull(apiSecurity, "apiSecurity");
        Objects.requireNonNull(apiInfo, "apiInfo");
    }

    /**
     * Returns the disabled options, for the standalone
     * {@code @GenerateStack} path where no application class supplies the
     * OpenAPI declarations.
     *
     * @return the shared disabled {@code OpenApiOptions}.
     */
    public static OpenApiOptions disabled() {

        return DISABLED;
    }
}
