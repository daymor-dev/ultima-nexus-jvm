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

package dev.daymor.ultimanexus.jvm.configuration.spring.patch;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchProperties;

/**
 * Spring-binding wrapper around the infrastructure-layer
 * {@link PatchProperties} record.
 *
 * <p>
 * Bound from {@code ultima-nexus.patch.*} application properties
 * by Spring Boot constructor-based binding. Absent properties fall
 * back to the framework defaults; supplied values take precedence.
 * Converts to the immutable infrastructure record via
 * {@link #toInfrastructureProperties()}.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.patch.default-strategy             = MERGE_DTO
 * ultima-nexus.patch.merge-null-semantic          = IGNORE
 * ultima-nexus.patch.pointer-check                = STRICT
 * ultima-nexus.patch.max-operations-per-request   = 1000
 * ultima-nexus.patch.max-array-growth-per-request = 1000
 * }
 *
 * @param  defaultStrategy          Strategy used when the request
 *                                  omits {@code Content-Type} or
 *                                  sends {@code application/json}.
 *                                  Defaults to
 *                                  {@link PatchStrategy#MERGE_DTO}.
 * @param  mergeNullSemantic        Null-handling policy for the
 *                                  {@code MERGE_DTO} strategy.
 *                                  Defaults to
 *                                  {@link MergeNullSemantic#IGNORE}.
 * @param  pointerCheck             JSON Patch path-validation
 *                                  strictness. Defaults to
 *                                  {@link PointerCheck#STRICT}.
 * @param  maxOperationsPerRequest  Global cap on JSON Patch
 *                                  operation count per request.
 *                                  Defaults to
 *                                  {@link PatchProperties#DEFAULT_MAX_OPERATIONS}.
 * @param  maxArrayGrowthPerRequest Global cap on the absolute
 *                                  number of new elements
 *                                  inserted into element-
 *                                  collection fields by a single
 *                                  request. Defaults to
 *                                  {@link PatchProperties#DEFAULT_MAX_ARRAY_GROWTH}.
 * @author                          Malcolm Rozé
 * @since                           0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.patch")
public record PatchConfigurationProperties(
    @Nullable PatchStrategy defaultStrategy, @Nullable MergeNullSemantic mergeNullSemantic,
    @Nullable PointerCheck pointerCheck, int maxOperationsPerRequest, int maxArrayGrowthPerRequest) {

    /**
     * Compact constructor applying defaults when fields are
     * absent from the properties source.
     */
    public PatchConfigurationProperties {

        if (defaultStrategy == null) {

            defaultStrategy = PatchStrategy.MERGE_DTO;
        }

        if (mergeNullSemantic == null) {

            mergeNullSemantic = MergeNullSemantic.DELETE;
        }

        if (pointerCheck == null) {

            pointerCheck = PointerCheck.STRICT;
        }

        if (maxOperationsPerRequest <= 0) {

            maxOperationsPerRequest = PatchProperties.DEFAULT_MAX_OPERATIONS;
        }

        if (maxArrayGrowthPerRequest <= 0) {

            maxArrayGrowthPerRequest = PatchProperties.DEFAULT_MAX_ARRAY_GROWTH;
        }
    }

    /**
     * Converts this Spring-binding wrapper into the immutable
     * infrastructure-layer record.
     *
     * @return The immutable patch configuration.
     */
    public PatchProperties toInfrastructureProperties() {

        return new PatchProperties(defaultStrategy, mergeNullSemantic, pointerCheck, maxOperationsPerRequest,
            maxArrayGrowthPerRequest);
    }
}
