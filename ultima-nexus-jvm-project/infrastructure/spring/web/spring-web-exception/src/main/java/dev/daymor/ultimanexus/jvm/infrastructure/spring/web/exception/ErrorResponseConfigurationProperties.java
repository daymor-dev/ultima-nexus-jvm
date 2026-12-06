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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring-binding wrapper around the infrastructure-layer
 * {@link ErrorResponseProperties} record.
 *
 * <p>
 * Bound from {@code ultima-nexus.errors.*} application properties
 * by Spring Boot constructor-based binding. It lives beside the
 * resolver it feeds rather than in either stack's configuration
 * module because both the servlet and the reactive auto-configuration
 * bind it — a caller reads the same {@code type} URI whichever
 * transport answered. Both fields are
 * optional — when {@code base-uri} is unset (the default), the
 * framework emits no RFC 9457 {@code type} member, which is
 * equivalent to {@code about:blank}. Adopters opt-in by pointing
 * the base URI at their own documentation site:
 * </p>
 *
 * <pre>{@code
 * ultima-nexus.errors.base-uri = https://docs.example.com/errors/
 * }</pre>
 *
 * @param  baseUri the absolute URI prefix appended with a problem
 *                 slug to form the response {@code type}; when
 *                 {@code null} or blank, no {@code type} is
 *                 emitted.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.errors")
public record ErrorResponseConfigurationProperties(@Nullable String baseUri) {

    /**
     * Converts this Spring-binding wrapper into the immutable
     * infrastructure-layer record consumed by the resolver.
     *
     * @return the immutable infrastructure properties.
     */
    public ErrorResponseProperties toInfrastructureProperties() {

        return new ErrorResponseProperties(baseUri);
    }
}
