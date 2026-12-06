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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination;

/**
 * Runtime configuration for
 * {@link PageRequestArgumentResolver}.
 *
 * <p>
 * Instances of this record are constructed by Spring Boot when
 * binding {@code ultima-nexus.pagination.*} application
 * properties. Defaults match typical REST-API expectations:
 * </p>
 * <ul>
 * <li>{@code defaultSize = 20} — the page size when
 * {@code ?size=} is absent.</li>
 * <li>{@code maxSize = 100} — the clamp applied when
 * {@code ?size=} exceeds this value.</li>
 * <li>{@code defaultRequestTotal = true} — whether to compute
 * totals by default; disable for high-traffic
 * infinite-scroll endpoints.</li>
 * </ul>
 *
 * {@snippet lang=properties :
 * ultima-nexus.pagination.default-size = 50
 * ultima-nexus.pagination.max-size     = 200
 * }
 *
 * @param  defaultSize         The page size used when
 *                             {@code ?size=} is absent.
 * @param  maxSize             The maximum clamp for the
 *                             {@code ?size=} query parameter.
 * @param  defaultRequestTotal Whether the resolver should
 *                             populate totals on the
 *                             returned page by default.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record PaginationProperties(int defaultSize, int maxSize, boolean defaultRequestTotal) {

    /** Default page size. */
    public static final int DEFAULT_SIZE = 20;

    /** Default maximum page size. */
    public static final int DEFAULT_MAX_SIZE = 100;

    /**
     * Canonical constructor validating bounds.
     */
    public PaginationProperties {

        if (defaultSize <= 0) {

            throw new IllegalArgumentException("defaultSize must be > 0, was " + defaultSize);
        }

        if (maxSize < defaultSize) {

            throw new IllegalArgumentException(
                "maxSize (" + maxSize + ") must be >= defaultSize (" + defaultSize + ")");
        }
    }

    /**
     * Returns the default configuration
     * ({@value #DEFAULT_SIZE} / {@value #DEFAULT_MAX_SIZE} /
     * totals enabled).
     *
     * @return A default {@code PaginationProperties}.
     */
    public static PaginationProperties defaults() {

        return new PaginationProperties(DEFAULT_SIZE, DEFAULT_MAX_SIZE, true);
    }
}
