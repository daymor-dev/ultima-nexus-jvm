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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;

/**
 * The CRUD operations, REST path, PATCH-surface configuration,
 * per-entity OpenAPI metadata, and rate-limit policy for the
 * generated controller.
 *
 * {@snippet :
 *
 * CrudApiInfo api = new CrudApiInfo(CrudOperationSet.ALL, "/companies", PatchInfo.defaults(), ApiMetaConfig.disabled(),
 *     RateLimitConfig.disabled());
 * }
 *
 * @param  operations  the enabled CRUD operations
 * @param  restPath    the REST path
 * @param  patch       the resolved PATCH surface configuration
 *                     (defaults to {@link PatchInfo#defaults()}
 *                     when {@code @Patch} is absent)
 * @param  apiMeta     the resolved per-entity OpenAPI metadata
 *                     ({@link ApiMetaConfig#disabled()} when
 *                     {@code @ApiMeta} is absent)
 * @param  rateLimit   the resolved per-entity rate-limit policy
 *                     ({@link RateLimitConfig#disabled()} when
 *                     {@code @RateLimit} is absent)
 * @param  featureFlag the resolved per-entity feature-flag gate
 *                     ({@link FeatureFlagConfig#absent()} when
 *                     {@code @FeatureFlag} is absent)
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record CrudApiInfo(
    CrudOperationSet operations, String restPath, PatchInfo patch, ApiMetaConfig apiMeta, RateLimitConfig rateLimit,
    FeatureFlagConfig featureFlag) {

    /**
     * Canonical constructor performing null-validation on every
     * component.
     */
    public CrudApiInfo {

        Objects.requireNonNull(operations, "operations");
        Objects.requireNonNull(restPath, "restPath");
        Objects.requireNonNull(patch, "patch");
        Objects.requireNonNull(apiMeta, "apiMeta");
        Objects.requireNonNull(rateLimit, "rateLimit");
        Objects.requireNonNull(featureFlag, "featureFlag");
    }

    /**
     * Convenience constructor that defaults the PATCH surface to
     * the framework's historical bare-annotation shape (single
     * {@code MERGE_DTO} strategy, leave-alone null semantics) and
     * leaves OpenAPI metadata and the rate-limit policy at their
     * inert defaults.
     *
     * @param operations the enabled CRUD operations
     * @param restPath   the REST path
     */
    public CrudApiInfo(final CrudOperationSet operations, final String restPath) {

        this(operations, restPath, PatchInfo.defaults(), ApiMetaConfig.disabled(), RateLimitConfig.disabled(),
            FeatureFlagConfig.absent());
    }

    /**
     * Convenience constructor that leaves OpenAPI metadata and the
     * rate-limit policy at their inert defaults.
     *
     * @param operations the enabled CRUD operations
     * @param restPath   the REST path
     * @param patch      the resolved PATCH surface configuration
     */
    public CrudApiInfo(final CrudOperationSet operations, final String restPath, final PatchInfo patch) {

        this(operations, restPath, patch, ApiMetaConfig.disabled(), RateLimitConfig.disabled(),
            FeatureFlagConfig.absent());
    }

    /**
     * Convenience constructor that leaves the rate-limit policy at
     * its inert default.
     *
     * @param operations the enabled CRUD operations
     * @param restPath   the REST path
     * @param patch      the resolved PATCH surface configuration
     * @param apiMeta    the resolved per-entity OpenAPI metadata
     */
    public CrudApiInfo(
        final CrudOperationSet operations, final String restPath, final PatchInfo patch, final ApiMetaConfig apiMeta) {

        this(operations, restPath, patch, apiMeta, RateLimitConfig.disabled(), FeatureFlagConfig.absent());
    }
}
