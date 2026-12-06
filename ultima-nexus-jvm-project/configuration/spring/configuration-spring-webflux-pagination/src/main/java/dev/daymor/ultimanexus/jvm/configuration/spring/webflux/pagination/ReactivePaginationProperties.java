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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.pagination;

import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PaginationProperties;

/**
 * Binds {@code ultima-nexus.pagination.*} for a reactive application.
 *
 * <p>
 * The property names, defaults, and meanings are the servlet stack's — a
 * reactive application configures pagination exactly as a blocking one does.
 * The binding is declared separately only because the servlet configuration
 * module carries Spring MVC and JPA, which a reactive application must not
 * have on its classpath.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * # ultima-nexus.pagination.default-size = 10
 * # ultima-nexus.pagination.max-size = 100
 * # ultima-nexus.pagination.default-request-total = true
 * }
 *
 * @param  defaultSize         The page size a request that names none
 *                             receives.
 * @param  maxSize             The largest page a request may ask for; a bigger
 *                             ask is clamped to it.
 * @param  defaultRequestTotal Whether a request that does not say computes the
 *                             total-element count.
 * @author                     Malcolm Rozé
 * @see                        PaginationProperties
 * @since                      0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.pagination")
public record ReactivePaginationProperties(int defaultSize, int maxSize, boolean defaultRequestTotal) {

    /**
     * Compact constructor applying the defaults for absent or nonsensical
     * values.
     */
    public ReactivePaginationProperties {

        if (defaultSize <= 0) {

            defaultSize = PaginationProperties.DEFAULT_SIZE;
        }

        if (maxSize <= 0) {

            maxSize = PaginationProperties.DEFAULT_MAX_SIZE;
        }
    }

    /**
     * Converts this Spring-binding wrapper into the immutable
     * infrastructure-layer record the parser takes.
     *
     * @return The immutable pagination configuration.
     */
    public PaginationProperties toInfrastructureProperties() {

        return new PaginationProperties(defaultSize, maxSize, defaultRequestTotal);
    }
}
