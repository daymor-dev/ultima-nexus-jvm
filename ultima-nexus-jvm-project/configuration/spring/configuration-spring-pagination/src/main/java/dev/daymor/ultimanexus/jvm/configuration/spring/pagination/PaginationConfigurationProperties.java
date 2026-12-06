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

package dev.daymor.ultimanexus.jvm.configuration.spring.pagination;

import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PaginationProperties;

/**
 * Spring-binding wrapper around the infrastructure-layer
 * {@link PaginationProperties} record.
 *
 * <p>
 * Bound from {@code ultima-nexus.pagination.*} application
 * properties by Spring Boot constructor-based binding. Converts
 * to the immutable infrastructure record via
 * {@link #toInfrastructureProperties()}.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.pagination.default-size          = 50
 * ultima-nexus.pagination.max-size              = 200
 * ultima-nexus.pagination.default-request-total = false
 * }
 *
 * @param  defaultSize         The page size used when
 *                             {@code ?size=} is absent.
 * @param  maxSize             The maximum clamp for the
 *                             {@code ?size=} query parameter.
 * @param  defaultRequestTotal Whether the resolver should
 *                             populate totals on the returned
 *                             page by default.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.pagination")
public record PaginationConfigurationProperties(int defaultSize, int maxSize, boolean defaultRequestTotal) {

    /**
     * Compact constructor applying defaults when fields are
     * absent from the properties source.
     */
    public PaginationConfigurationProperties {

        if (defaultSize <= 0) {

            defaultSize = PaginationProperties.DEFAULT_SIZE;
        }

        if (maxSize <= 0) {

            maxSize = PaginationProperties.DEFAULT_MAX_SIZE;
        }
    }

    /**
     * Converts this Spring-binding wrapper into the immutable
     * infrastructure-layer record.
     *
     * @return The immutable pagination configuration.
     */
    public PaginationProperties toInfrastructureProperties() {

        return new PaginationProperties(defaultSize, maxSize, defaultRequestTotal);
    }
}
