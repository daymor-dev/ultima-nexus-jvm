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
 * Topology selector for {@link GenerateDto} — controls whether the
 * generated CRUD surface exposes the entity directly at the wire or
 * inserts a DTO layer between the wire and the persistence entity.
 *
 * <p>
 * The framework's recommended shape is {@link #SPLIT} — clean
 * separation between the business domain (the user-written type),
 * the persistence entity (generated, JPA-annotated), and the wire
 * DTOs (generated, immutable records). Each layer is mapped to the
 * next via a generated MapStruct mapper. {@link #SINGLE} is a
 * compact variant that unifies request and response into one DTO.
 * {@link #NONE} skips DTOs entirely and lets the persistence entity
 * cross every layer — useful for demos, internal tools, or
 * performance-sensitive paths where the mapping cost is unwanted.
 * </p>
 *
 * {@snippet :
 * // Default — full clean topology: domain (user type) + entity + Request + Response
 * @GenerateStack
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Compact — one Dto record acts as both request and response
 * @GenerateStack
 * @GenerateDto(mode = GenerateDtoMode.SINGLE)
 * public record Tag(@Nullable UUID id, String label) {}
 *
 * // No DTO — the generated entity is the wire type (current framework behavior)
 * @GenerateStack
 * @GenerateDto(mode = GenerateDtoMode.NONE)
 * public record AuditEvent(@Nullable UUID id, String detail) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateDto
 * @see    DtoTarget
 * @since  0.9.0
 */
public enum GenerateDtoMode {

    /**
     * No DTO layer — the generated persistence entity is the
     * request body, the response body, and the application-layer
     * type. No mappers are generated.
     *
     * <p>
     * Choose this for demos, internal tools, or services where the
     * additional allocation of a DTO record per request is not
     * worth the layering benefit. Validation propagation and
     * RFC 9457 problem details still apply — they operate on the
     * entity directly.
     * </p>
     */
    NONE,

    /**
     * One unified DTO record acts as both request and response.
     *
     * <p>
     * Generates {@code {Entity}Dto} (or the suffix configured via
     * {@link DtoNaming#dtoSuffix()}), plus the Domain↔Entity and
     * Domain↔Dto MapStruct mappers. Field membership defaults
     * apply: id and {@code @Version} fields are still present on
     * the unified DTO (they're needed for response and patch
     * addressing). Use {@link DtoField} to deviate per field.
     * </p>
     */
    SINGLE,

    /**
     * Split request / response / patch-request DTOs.
     *
     * <p>
     * Generates {@code {Entity}Request} (write-side, excludes id /
     * {@code @Version} / audit fields by default),
     * {@code {Entity}Response} (read-side, includes everything not
     * marked entity-only), and — when the entity also carries
     * {@code @Patch} — {@code {Entity}PatchRequest} (every field
     * nullable). Two mappers are generated: Domain↔Entity and
     * Domain↔DTOs. This is the default and the recommended shape
     * for production REST APIs.
     * </p>
     */
    SPLIT
}
