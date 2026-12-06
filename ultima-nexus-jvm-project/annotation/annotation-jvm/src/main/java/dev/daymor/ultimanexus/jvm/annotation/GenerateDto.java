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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Selects the DTO topology for the annotated type and provides
 * user-supplied class hatches for the generated DTOs and mapper.
 *
 * <p>
 * The framework generates three distinct types per CRUD entity in
 * the default {@link GenerateDtoMode#SPLIT} mode:
 * </p>
 * <ul>
 * <li>The user-written type is the <b>business domain</b>.</li>
 * <li>{@code {Entity}Entity} (generated, JPA-annotated) is the
 * <b>persistence entity</b>.</li>
 * <li>{@code {Entity}Request}, {@code {Entity}Response} (and
 * {@code {Entity}PatchRequest} when {@code @Patch} is present)
 * are the <b>wire DTOs</b>.</li>
 * </ul>
 *
 * <p>
 * Two MapStruct mappers bridge the layers: Domain↔Entity (used by
 * the persistence layer) and Domain↔DTOs (used by the adapter
 * layer). The {@code Adaptable<S, T, STOP>} pipeline composes the
 * mapper stages with cross-cutting concerns (validation,
 * enrichment, permission filtering).
 * </p>
 *
 * <p>
 * When the annotation is absent the framework still generates the
 * full {@link GenerateDtoMode#SPLIT} topology with sensible
 * defaults — this annotation is only required to deviate. Choose
 * {@link GenerateDtoMode#NONE} to skip the DTO layer entirely
 * (entity flows through every layer, no mappers), or
 * {@link GenerateDtoMode#SINGLE} for a single combined DTO acting
 * as both request and response.
 * </p>
 *
 * <p>
 * <b>Naming and packaging</b> (suffixes for generated classes,
 * sub-packages for DTOs, entity, and model impl) live on the
 * sibling {@link DtoNaming} annotation. {@code @DtoNaming} is
 * optional — the framework's defaults are production-correct.
 * </p>
 *
 * <p>
 * <b>Per-field DTO membership</b> (which DTOs include each field,
 * read-only / write-only shortcuts, per-DTO field renaming) lives
 * on the tier-3 {@link DtoField} annotation.
 * </p>
 *
 * {@snippet :
 * // Default — split request / response, two mappers, full clean topology.
 * @GenerateStack
 * public record Company(@Nullable UUID id, @NotBlank String name) {}
 *
 * // User-supplied request DTO, framework generates the response DTO.
 * @GenerateStack
 * @GenerateDto(request = MyCompanyRequest.class)
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Compact single-DTO mode with a user-supplied mapper.
 * @GenerateStack
 * @GenerateDto(mode = GenerateDtoMode.SINGLE, mapper = MyTagMapper.class)
 * public record Tag(@Nullable UUID id, String label) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateDtoMode
 * @see    DtoNaming
 * @see    DtoField
 * @see    DtoTarget
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateDto {

    /**
     * Topology selector. Default {@link GenerateDtoMode#SPLIT}.
     *
     * @return the DTO topology mode
     */
    GenerateDtoMode mode() default GenerateDtoMode.SPLIT;

    /**
     * User-provided request DTO class. When set, the framework
     * skips request-DTO codegen and wires the supplied class
     * through the adapter layer.
     *
     * @return the request class, or {@code void.class} for
     *         auto-generated
     */
    Class<?> request() default void.class;

    /**
     * User-provided response DTO class. When set, the framework
     * skips response-DTO codegen and wires the supplied class
     * through the adapter layer.
     *
     * @return the response class, or {@code void.class} for
     *         auto-generated
     */
    Class<?> response() default void.class;

    /**
     * User-provided patch request DTO class. When set, the
     * framework skips patch-DTO codegen and wires the supplied
     * class through the adapter layer.
     *
     * @return the patch class, or {@code void.class} for
     *         auto-generated
     */
    Class<?> patch() default void.class;

    /**
     * User-provided unified DTO class for
     * {@link GenerateDtoMode#SINGLE} mode. Ignored in other
     * modes.
     *
     * @return the unified DTO class, or {@code void.class} for
     *         auto-generated
     */
    Class<?> dto() default void.class;

    /**
     * User-provided MapStruct mapper class covering BOTH the
     * Domain↔DTO and Domain↔Entity directions in a single
     * interface. When set, the framework skips both mapper
     * interfaces' codegen and wires the supplied class through
     * the adapter and persistence layers.
     *
     * <p>
     * Mutually exclusive with {@link #dtoMapper()} and
     * {@link #entityMapper()}; when {@code mapper} is set, the
     * two split attributes are ignored and a warning is emitted
     * if either of them is also set.
     * </p>
     *
     * @return the combined mapper class, or {@code void.class}
     *         for auto-generated
     */
    Class<?> mapper() default void.class;

    /**
     * User-provided MapStruct mapper class covering ONLY the
     * Domain↔DTO direction. When set, the framework skips the
     * Domain↔DTO mapper codegen but still emits the Domain↔Entity
     * mapper.
     *
     * <p>
     * Ignored when {@link #mapper()} is set.
     * </p>
     *
     * @return the Domain↔DTO mapper class, or {@code void.class}
     *         for auto-generated
     */
    Class<?> dtoMapper() default void.class;

    /**
     * User-provided MapStruct mapper class covering ONLY the
     * Domain↔Entity direction. When set, the framework skips the
     * Domain↔Entity mapper codegen but still emits the Domain↔DTO
     * mapper.
     *
     * <p>
     * Ignored when {@link #mapper()} is set.
     * </p>
     *
     * @return the Domain↔Entity mapper class, or
     *         {@code void.class} for auto-generated
     */
    Class<?> entityMapper() default void.class;

    /**
     * Validation groups every write body is validated against — create
     * and replacement alike. When non-empty, they take the place of
     * {@code jakarta.validation.groups.Default}: every generated handler
     * binding the entity's request type declares its body as
     * {@code @Validated({groups}) @RequestBody}, so Spring validates the
     * body against exactly these groups (plus the per-operation groups of
     * {@link #createGroups()} and {@link #replaceGroups()}). Constraints
     * declared without {@code groups} belong to {@code Default}; list
     * {@code Default.class} here to enforce them too.
     *
     * {@snippet :
     * @GenerateStack
     * @GenerateDto(validationGroups = {
     *     Default.class, DraftChecks.class
     * })
     * public record Campaign(
     *     @Nullable UUID id, @NotBlank String name, @PositiveOrZero(groups = DraftChecks.class) Double budget) {}
     * }
     *
     * @return the validation group classes of every write
     */
    Class<?>[] validationGroups() default {};

    /**
     * Validation groups a create body is additionally validated against —
     * {@code POST}, a parent's sub-resource create and the bulk create.
     * They are added to {@link #validationGroups()} (or to
     * {@code Default} when that is empty) and to the framework's
     * {@code RequiredOnCreate} group; a replacement does not check them.
     *
     * {@snippet :
     * @GenerateStack
     * @GenerateDto(createGroups = OnCreate.class)
     * public record Campaign(
     *     @Nullable UUID id, @NotBlank String name, @Nullable @NotBlank(groups = OnCreate.class) String owner) {}
     * // POST without owner: 400; PUT without owner: accepted
     * }
     *
     * @return the validation group classes added on create
     */
    Class<?>[] createGroups() default {};

    /**
     * Validation groups a full-replacement body is additionally validated
     * against — {@code PUT}, the bulk replace and the filtered update
     * template. They are added to {@link #validationGroups()} (or to
     * {@code Default} when that is empty); a create does not check them.
     * A {@code PATCH} body is partial and is validated by the patch
     * payload parser, not against any of these groups.
     *
     * {@snippet :
     * @GenerateStack
     * @GenerateDto(replaceGroups = OnReplace.class)
     * public record Campaign(
     *     @Nullable UUID id, @NotBlank String name, @Nullable @NotBlank(groups = OnReplace.class) String changeNote) {}
     * // PUT without changeNote: 400; POST without changeNote: accepted
     * }
     *
     * @return the validation group classes added on replacement
     */
    Class<?>[] replaceGroups() default {};
}
