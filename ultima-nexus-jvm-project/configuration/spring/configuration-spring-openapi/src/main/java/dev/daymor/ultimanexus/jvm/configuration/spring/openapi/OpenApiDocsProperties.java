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

package dev.daymor.ultimanexus.jvm.configuration.spring.openapi;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The documentation endpoints of an application under the {@code ultima-nexus.openapi} prefix: whether the
 * Swagger UI and the JSON specification are served, and where.
 *
 * <p>
 * Each key translates into the springdoc setting named on its component, through
 * {@link OpenApiDocsPostProcessor}. The springdoc keys keep working and win where an application sets both.
 * A key left unset contributes nothing, so springdoc's default applies. The {@code info} block and the
 * {@code servers} of the specification are bound by {@link OpenApiProperties}.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties (production: no interactive UI, spec under a fixed path)
 * ultima-nexus.openapi.ui-enabled = false
 * ultima-nexus.openapi.api-docs-path = /openapi
 * }
 *
 * @param  uiEnabled      whether the Swagger UI is served; translates into
 *                        {@code springdoc.swagger-ui.enabled}.
 * @param  apiDocsEnabled whether the JSON specification endpoint is served; translates into
 *                        {@code springdoc.api-docs.enabled}.
 * @param  apiDocsPath    the path of the JSON specification endpoint; translates into
 *                        {@code springdoc.api-docs.path}.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
@ConfigurationProperties(prefix = OpenApiDocsProperties.PREFIX)
public record OpenApiDocsProperties(
    @Nullable Boolean uiEnabled, @Nullable Boolean apiDocsEnabled, @Nullable String apiDocsPath) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.openapi";
}
