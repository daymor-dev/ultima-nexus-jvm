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

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

/**
 * Per-entity layer-type bundle that distinguishes the physical
 * types involved in a fully-generated CRUD stack when
 * {@code @GenerateDto} is enabled — the wire-shaped DTOs, the
 * application-layer domain model, and the persistence-layer JPA
 * entity — plus the two MapStruct mapper interfaces that bridge
 * them.
 *
 * <p>
 * Three modes are supported, each represented as a {@code DtoTypology}
 * shape:
 * </p>
 * <ul>
 * <li><b>{@code NONE}</b> — every boundary type collapses to the
 * JPA entity. {@link #SAME} represents this sentinel; callers using
 * {@link #dtoTypeOr(ClassName)} / {@link #domainTypeOr(ClassName)}
 * with the entity type as fallback get the historical pre-DTO
 * behaviour.</li>
 * <li><b>{@code SINGLE}</b> — one unified {@code {Entity}Dto}
 * record acts as both request and response. {@link #single} builds
 * this shape; {@link #requestTypeOr(ClassName)} and
 * {@link #responseTypeOr(ClassName)} both resolve to that single DTO
 * type.</li>
 * <li><b>{@code SPLIT}</b> — request and response are physically
 * distinct records; an optional {@code {Entity}PatchRequest} record
 * is emitted when the entity declares {@code @Patch}. {@link #split}
 * builds this shape; the per-target accessors return the matching
 * record.</li>
 * </ul>
 *
 * <p>
 * Generators select the appropriate type at each layer boundary
 * via the convenience accessors on {@link EntityMetadata}:
 * {@code requestTypeName()} / {@code responseTypeName()} /
 * {@code patchRequestTypeName()} at controller boundaries,
 * {@code domainTypeName()} at service / output-port boundaries,
 * {@code entityTypeName()} at repository boundaries. When
 * {@link #isSame()} returns {@code true} all the {@code *Or}
 * accessors resolve to the fallback so generators with no DTO branch
 * keep producing the historical output.
 * </p>
 *
 * @param  isSame           {@code true} when all boundary types
 *                          collapse to the entity type (NONE mode);
 *                          {@code false} when the types are
 *                          physically distinct (SINGLE / SPLIT)
 * @param  types            the DTO-side type bundle (unified DTO
 *                          for SINGLE, request + response + optional
 *                          patch-request for SPLIT), or {@code null}
 *                          when {@code isSame == true}
 * @param  domainType       the application-layer domain type, or
 *                          {@code null} when {@code isSame == true}
 * @param  dtoMapperType    the Domain↔Dto MapStruct mapper, or
 *                          {@code null} when {@code isSame == true}
 * @param  entityMapperType the Domain↔Entity MapStruct mapper, or
 *                          {@code null} when {@code isSame == true}
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record DtoTypology(
    boolean isSame, @Nullable DtoTypes types, @Nullable ClassName domainType, @Nullable ClassName dtoMapperType,
    @Nullable ClassName entityMapperType) {

    /**
     * Sentinel typology for NONE mode where the three boundary types
     * collapse to the entity type. Callers using the {@code *Or}
     * accessors with the entity type as fallback get the historical
     * single-type behaviour.
     */
    public static final DtoTypology SAME = new DtoTypology(true, null, null, null, null);

    /** Forward DTO-mapper method name for the SINGLE-mode unified DTO. */
    public static final String TO_DTO_METHOD = "toDto";

    /** Forward DTO-mapper method name for the SPLIT-mode response record. */
    public static final String TO_RESPONSE_METHOD = "toResponse";

    /**
     * Creates a typology for SINGLE mode — one unified DTO record
     * acts as both request and response.
     *
     * @param  dtoType          the wire DTO type
     * @param  domainType       the application-layer domain type
     * @param  dtoMapperType    the Domain↔Dto MapStruct mapper
     * @param  entityMapperType the Domain↔Entity MapStruct mapper
     * @return                  a SINGLE-mode typology
     */
    public static DtoTypology single(
        final ClassName dtoType, final ClassName domainType, final ClassName dtoMapperType,
        final ClassName entityMapperType) {

        return new DtoTypology(false, DtoTypes.singleDto(dtoType), domainType, dtoMapperType, entityMapperType);
    }

    /**
     * Creates a typology for SPLIT mode — distinct request and
     * response records, plus an optional patch-request record when
     * {@code @Patch} is declared on the entity.
     *
     * @param  requestType      the wire request DTO type
     * @param  responseType     the wire response DTO type
     * @param  patchRequestType the wire patch-request DTO type, or
     *                          {@code null} when the entity has no
     *                          {@code @Patch} declaration
     * @param  domainType       the application-layer domain type
     * @param  dtoMapperType    the Domain↔Dto MapStruct mapper
     * @param  entityMapperType the Domain↔Entity MapStruct mapper
     * @return                  a SPLIT-mode typology
     */
    public static DtoTypology split(
        final ClassName requestType, final ClassName responseType, @Nullable final ClassName patchRequestType,
        final ClassName domainType, final ClassName dtoMapperType, final ClassName entityMapperType) {

        return new DtoTypology(false, DtoTypes.splitDtos(requestType, responseType, patchRequestType), domainType,
            dtoMapperType, entityMapperType);
    }

    /**
     * Returns the unified DTO type when this typology is SINGLE,
     * the response type when SPLIT (closest analogue to "the DTO"),
     * or the given fallback when this typology is {@link #SAME}.
     *
     * @param  fallback the type to return when the typology is
     *                  {@link #SAME}
     * @return          the DTO type, or {@code fallback}
     */
    public ClassName dtoTypeOr(final ClassName fallback) {

        return firstNonNull(fallback, dtoOrResponse(types));
    }

    /**
     * Returns the request DTO type — the unified DTO when SINGLE,
     * the request record when SPLIT, or the given fallback when
     * the typology is {@link #SAME}.
     *
     * @param  fallback the type to return when the typology is
     *                  {@link #SAME}
     * @return          the request DTO type, or {@code fallback}
     */
    public ClassName requestTypeOr(final ClassName fallback) {

        return firstNonNull(fallback, requestOrDto(types));
    }

    /**
     * Returns the response DTO type — the unified DTO when SINGLE,
     * the response record when SPLIT, or the given fallback when
     * the typology is {@link #SAME}.
     *
     * @param  fallback the type to return when the typology is
     *                  {@link #SAME}
     * @return          the response DTO type, or {@code fallback}
     */
    public ClassName responseTypeOr(final ClassName fallback) {

        return firstNonNull(fallback, responseOrDto(types));
    }

    /**
     * Returns the patch-request DTO type, or {@code null} when the
     * entity has no {@code @Patch} declaration (or when the typology
     * is {@link #SAME} / SINGLE mode).
     *
     * @return the patch-request DTO type, or {@code null}
     */
    @Nullable
    public ClassName patchRequestType() {

        if (isSame || types == null) {

            return null;
        }
        return types.patchRequest();
    }

    /**
     * Returns the application-layer domain type, or the given
     * fallback when this typology is {@link #SAME}.
     *
     * @param  fallback the type to return when the typology is
     *                  {@link #SAME}
     * @return          the domain type, or {@code fallback}
     */
    public ClassName domainTypeOr(final ClassName fallback) {

        if (isSame || domainType == null) {

            return fallback;
        }
        return domainType;
    }

    /**
     * Returns the name of the generated DTO-mapper method that maps
     * the application-layer domain object to the outbound wire
     * response: {@code toDto} in SINGLE mode, {@code toResponse} in
     * SPLIT mode, or the empty string in {@link #SAME} mode where
     * the domain object is serialised directly with no mapping.
     *
     * @return the forward mapper method name, or {@code ""} when no
     *         response mapping is required ({@link #SAME} mode)
     */
    public String responseMapperMethod() {

        if (isSame || types == null) {

            return "";
        }

        if (types.dto() != null) {

            return TO_DTO_METHOD;
        }
        return TO_RESPONSE_METHOD;
    }

    private ClassName firstNonNull(final ClassName fallback, @Nullable final ClassName candidate) {

        if (isSame || types == null || candidate == null) {

            return fallback;
        }
        return candidate;
    }

    @Nullable
    private static ClassName dtoOrResponse(@Nullable final DtoTypes typeBundle) {

        if (typeBundle == null) {

            return null;
        }

        if (typeBundle.dto() != null) {

            return typeBundle.dto();
        }
        return typeBundle.response();
    }

    @Nullable
    private static ClassName requestOrDto(@Nullable final DtoTypes typeBundle) {

        if (typeBundle == null) {

            return null;
        }

        if (typeBundle.request() != null) {

            return typeBundle.request();
        }
        return typeBundle.dto();
    }

    @Nullable
    private static ClassName responseOrDto(@Nullable final DtoTypes typeBundle) {

        if (typeBundle == null) {

            return null;
        }

        if (typeBundle.response() != null) {

            return typeBundle.response();
        }
        return typeBundle.dto();
    }

    /**
     * DTO-side type bundle. Holds either the unified DTO type
     * (SINGLE mode) or the request / response / optional
     * patch-request triple (SPLIT mode). Exactly one of
     * {@code dto} or ({@code request} + {@code response}) is
     * non-{@code null}; {@code patchRequest} is {@code null} in
     * SINGLE mode and in SPLIT mode without {@code @Patch}.
     *
     * @param  dto          the unified DTO type when SINGLE,
     *                      {@code null} when SPLIT
     * @param  request      the request DTO type when SPLIT,
     *                      {@code null} when SINGLE
     * @param  response     the response DTO type when SPLIT,
     *                      {@code null} when SINGLE
     * @param  patchRequest the patch-request DTO type when SPLIT
     *                      and {@code @Patch} is present;
     *                      {@code null} otherwise
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record DtoTypes(
        @Nullable ClassName dto, @Nullable ClassName request, @Nullable ClassName response,
        @Nullable ClassName patchRequest) {

        /**
         * Factory for the SINGLE-mode shape — one unified DTO
         * record acts as both request and response.
         *
         * @param  dto the unified DTO type
         * @return     a SINGLE-mode type bundle
         */
        public static DtoTypes singleDto(final ClassName dto) {

            return new DtoTypes(dto, null, null, null);
        }

        /**
         * Factory for the SPLIT-mode shape — distinct request and
         * response records, plus an optional patch-request record.
         *
         * @param  request      the request DTO type
         * @param  response     the response DTO type
         * @param  patchRequest the patch-request DTO type, or
         *                      {@code null} when the entity has no
         *                      {@code @Patch} declaration
         * @return              a SPLIT-mode type bundle
         */
        public static DtoTypes splitDtos(
            final ClassName request, final ClassName response, @Nullable final ClassName patchRequest) {

            return new DtoTypes(null, request, response, patchRequest);
        }
    }
}
