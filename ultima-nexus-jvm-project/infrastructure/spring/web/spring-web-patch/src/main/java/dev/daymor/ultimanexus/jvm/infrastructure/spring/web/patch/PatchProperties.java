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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;

/**
 * Runtime configuration for the PATCH cross-cutting utilities.
 *
 * <p>
 * Instances of this record are constructed by Spring Boot when
 * binding {@code ultima-nexus.patch.*} application properties.
 * Defaults match the framework's bare {@code @Patch} behaviour:
 * </p>
 * <ul>
 * <li>{@code defaultStrategy = MERGE_DTO} — strategy applied when
 * the request omits {@code Content-Type} or sends
 * {@code application/json}.</li>
 * <li>{@code mergeNullSemantic = IGNORE} — the partial-DTO
 * default; switch to {@code DELETE} to interpret unset fields
 * as RFC 7396 deletion under {@code application/json}, or
 * {@code REJECT} to fail the request when any field is
 * {@code null}.</li>
 * <li>{@code pointerCheck = STRICT} — JSON Patch operations whose
 * {@code path} references an unknown field fail at parse time
 * rather than apply time.</li>
 * <li>{@code maxOperationsPerRequest = 1000} — global cap on JSON
 * Patch operation count; per-entity overrides via
 * {@code @Patch(maxOperationsPerRequest = ...)}.</li>
 * <li>{@code maxArrayGrowthPerRequest = 1000} — defence-in-depth
 * cap on the absolute number of new elements that JSON Patch
 * {@code add} operations may insert into element-collection
 * fields per request. Defends against compute-amplification
 * DoS via repeated {@code add /tags/0} (each insert at index 0
 * is O(N) on {@link java.util.ArrayList}).</li>
 * </ul>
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
 * @param  mergeNullSemantic        Null-handling policy for the
 *                                  {@code MERGE_DTO} strategy.
 * @param  pointerCheck             JSON Patch path-validation
 *                                  strictness.
 * @param  maxOperationsPerRequest  Global cap on JSON Patch
 *                                  operation count per request.
 * @param  maxArrayGrowthPerRequest Global cap on the absolute
 *                                  number of new elements
 *                                  inserted into element-
 *                                  collection fields by a single
 *                                  JSON Patch request. Counts the
 *                                  net positive growth across all
 *                                  {@code add} ops on
 *                                  {@code List<>}-shaped element-
 *                                  collections.
 * @author                          Malcolm Rozé
 * @since                           0.9.0
 */
public record PatchProperties(
    PatchStrategy defaultStrategy, MergeNullSemantic mergeNullSemantic, PointerCheck pointerCheck,
    int maxOperationsPerRequest, int maxArrayGrowthPerRequest) {

    /** Default global cap on JSON Patch operation count per request. */
    public static final int DEFAULT_MAX_OPERATIONS = 1000;

    /** Default global cap on absolute element-collection growth per request. */
    public static final int DEFAULT_MAX_ARRAY_GROWTH = 1000;

    /**
     * Canonical constructor validating bounds.
     */
    public PatchProperties {

        if (maxOperationsPerRequest <= 0) {

            throw new IllegalArgumentException("maxOperationsPerRequest must be > 0, was " + maxOperationsPerRequest);
        }

        if (maxArrayGrowthPerRequest <= 0) {

            throw new IllegalArgumentException("maxArrayGrowthPerRequest must be > 0, was " + maxArrayGrowthPerRequest);
        }
    }

    /**
     * Returns the default configuration ({@code MERGE_DTO} /
     * {@code IGNORE} / {@code STRICT} /
     * {@value #DEFAULT_MAX_OPERATIONS} / {@value #DEFAULT_MAX_ARRAY_GROWTH}).
     *
     * @return A default {@code PatchProperties}.
     */
    public static PatchProperties defaults() {

        return new PatchProperties(PatchStrategy.MERGE_DTO, MergeNullSemantic.DELETE, PointerCheck.STRICT,
            DEFAULT_MAX_OPERATIONS, DEFAULT_MAX_ARRAY_GROWTH);
    }
}
