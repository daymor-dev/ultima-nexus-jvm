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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@code @ApiSecurity} declaration off an application class.
 *
 * <p>
 * Resolution is language-neutral, so an application written in either input
 * language declares its OpenAPI security schemes the same way.
 * </p>
 *
 * {@snippet :
 *
 * ApiSecurityConfig config = ApiSecurityResolver.resolve(applicationType);
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiSecurityConfig
 * @since  0.9.0
 */
public final class ApiSecurityResolver {

    /** Fully-qualified name of the API-security annotation. */
    public static final String API_SECURITY_FQN = "dev.daymor.ultimanexus.jvm.annotation.ApiSecurity";

    /** The annotation member listing the schemes. */
    private static final String SCHEMES_ATTR = "schemes";

    /** The annotation member naming the default scheme. */
    private static final String DEFAULT_SCHEME_ATTR = "defaultScheme";

    private ApiSecurityResolver() {

        // Not instantiable
    }

    /**
     * Resolves the API-security configuration declared on a type.
     *
     * @param  type the annotated declaration.
     * @return      the resolved configuration, disabled when the type
     *              carries no {@code @ApiSecurity}.
     */
    public static ApiSecurityConfig resolve(final SourceType type) {

        final Optional<SourceAnnotation> annotation = type.annotation(API_SECURITY_FQN);

        if (annotation.isEmpty()) {

            return ApiSecurityConfig.disabled();
        }
        final List<ApiSecurityConfig.Scheme> schemes = readSchemes(annotation.get());
        final String defaultName = annotation.get().stringValue(DEFAULT_SCHEME_ATTR).orElse("");
        final String resolvedDefault;

        if (defaultName.isEmpty()) {

            resolvedDefault = schemes.iterator().next().schemeName();
        } else {

            resolvedDefault = defaultName;
        }
        return new ApiSecurityConfig(true, schemes, resolvedDefault);
    }

    private static List<ApiSecurityConfig.Scheme> readSchemes(final SourceAnnotation annotation) {

        final List<ApiSecurityConfig.Scheme> result = new ArrayList<>();

        for (final String constant: annotation.enumArrayValue(SCHEMES_ATTR)) {

            result.add(ApiSecurityConfig.Scheme.valueOf(constant));
        }

        if (result.isEmpty()) {

            return List.of(ApiSecurityConfig.Scheme.BEARER_JWT);
        }
        return List.copyOf(result);
    }
}
