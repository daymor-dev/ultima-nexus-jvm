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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

/**
 * Whether the entity exposes a PATCH endpoint, which decides if a SPLIT
 * topology emits a {@code {Entity}PatchRequest} record.
 *
 * <p>
 * A PATCH request body is only generated when something can receive it. An
 * entity with no PATCH endpoint would otherwise carry a request record no
 * caller could ever send.
 * </p>
 *
 * {@snippet :
 *
 * DtoTypology typology = DtoTypologyFactory.build(dtoConfig, dtoNaming, sourcePackage, className, sourceType,
 *     PatchSurface.of(operations.hasPatchById()));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum PatchSurface {

    /** The entity exposes a PATCH endpoint, so a patch-request record is generated. */
    PRESENT,

    /** The entity exposes no PATCH endpoint, so no patch-request record is generated. */
    ABSENT;

    /**
     * Returns the surface matching a resolved PATCH-endpoint decision.
     *
     * @param  declared whether a PATCH endpoint is generated
     * @return          {@link #PRESENT} when declared, {@link #ABSENT} otherwise
     */
    public static PatchSurface of(final boolean declared) {

        if (declared) {

            return PRESENT;
        }
        return ABSENT;
    }

    /**
     * Returns whether a patch-request record should be emitted.
     *
     * @return {@code true} when this is {@link #PRESENT}
     */
    public boolean isPresent() {

        return this == PRESENT;
    }
}
