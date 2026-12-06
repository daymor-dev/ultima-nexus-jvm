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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Per-field DTO membership selector used by {@link DtoField} to
 * include, exclude, or rename a field within specific generated
 * DTOs.
 *
 * <p>
 * Without {@link DtoField}, the framework applies sensible
 * auto-defaults per field based on the field's semantic role (id
 * fields land in {@link #RESPONSE} and {@link #PATCH_REQUEST}
 * only, {@code jakarta.persistence.Version}-marked fields the same,
 * audit fields in {@link #RESPONSE} only, soft-delete flags in
 * {@link #NONE}, and so on). Most fields will therefore have no
 * annotation at all. Use this enum only when overriding the
 * defaults.
 * </p>
 *
 * <p>
 * The {@link #SINGLE} value is the unified DTO emitted by
 * {@link GenerateDtoMode#SINGLE}. The {@link #NONE} value means
 * "entity-only" — the field is never exposed at the wire,
 * regardless of mode. {@link #ALL} is the default and means "every
 * generated DTO the field's semantic role permits."
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record User(
 *     @Nullable UUID id,                                       // auto: RESPONSE + PATCH_REQUEST
 *     @NotBlank String email,                                  // ALL
 *     @DtoField(writeOnly = true) @NotBlank String password,   // REQUEST + PATCH_REQUEST only
 *     @DtoField(readOnly = true) BigDecimal lifetimeRevenue,   // RESPONSE only
 *     @DtoField(only = {
 *         DtoTarget.NONE
 *     }) int internalScore   // entity-only — never on the wire
 *     ){
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DtoField
 * @see    GenerateDto
 * @since  0.9.0
 */
public enum DtoTarget {

    /**
     * The generated {@code {Entity}Request} record (write-side
     * input). Populated by {@link GenerateDtoMode#SPLIT}.
     */
    REQUEST,

    /**
     * The generated {@code {Entity}Response} record (read-side
     * output). Populated by {@link GenerateDtoMode#SPLIT}.
     */
    RESPONSE,

    /**
     * The generated {@code {Entity}PatchRequest} record (partial
     * update input). Populated by {@link GenerateDtoMode#SPLIT}
     * when {@code @Patch} is present on the entity.
     */
    PATCH_REQUEST,

    /**
     * The unified {@code {Entity}Dto} record acting as both
     * request and response. Populated by
     * {@link GenerateDtoMode#SINGLE}.
     */
    SINGLE,

    /**
     * Sentinel value meaning "entity only — never exposed at the
     * wire." A field marked with {@code @DtoField(only = NONE)}
     * is generated on the persistence entity but excluded from
     * every DTO, regardless of mode.
     */
    NONE,

    /**
     * Sentinel value meaning "every DTO the field's semantic role
     * permits." This is the default — without {@link DtoField} on
     * a field, the auto-default rules drive membership.
     */
    ALL
}
