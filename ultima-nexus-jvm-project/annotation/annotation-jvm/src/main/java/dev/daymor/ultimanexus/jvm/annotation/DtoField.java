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
 * Controls per-field membership and naming within the generated
 * DTOs (Request / Response / PatchRequest / Dto) emitted by
 * {@link GenerateDto}.
 *
 * <p>
 * Without this annotation, the framework applies sensible
 * auto-defaults based on the field's semantic role:
 * </p>
 * <ul>
 * <li>Id fields and {@code @Version} fields appear in
 * {@link DtoTarget#RESPONSE} and {@link DtoTarget#PATCH_REQUEST}
 * only — the server allocates / increments them, so write
 * requests must not carry them.</li>
 * <li>{@code @CreatedDate} / {@code @CreatedBy} /
 * {@code @LastModifiedDate} / {@code @LastModifiedBy} appear in
 * {@link DtoTarget#RESPONSE} only — server-controlled.</li>
 * <li>Soft-delete flags appear in {@link DtoTarget#NONE} — never
 * exposed at the wire.</li>
 * <li>{@code @Formula}-derived fields appear in
 * {@link DtoTarget#RESPONSE} only — read-only by definition.</li>
 * <li>Every other field appears in {@link DtoTarget#ALL}
 * generated DTOs.</li>
 * </ul>
 *
 * <p>
 * Use this annotation only to deviate from the auto-defaults.
 * </p>
 *
 * <p>
 * <b>Validation rules enforced at compile time:</b>
 * </p>
 * <ul>
 * <li>{@link #only()} and {@link #exclude()} cannot both be
 * non-default on the same field.</li>
 * <li>{@link #readOnly()} and {@link #writeOnly()} cannot both
 * be {@code true}.</li>
 * <li>{@link #rename()} with {@link #in()} referencing a DTO
 * the field is excluded from is rejected.</li>
 * <li>{@link #only()} {@code = { NONE }} on the id field is
 * rejected — the entity cannot be addressed without an id in
 * responses and patches.</li>
 * <li>{@link #only()} {@code = { REQUEST }} on a
 * {@code @Version} field is rejected — optimistic-lock detection
 * requires the version on responses and patches.</li>
 * <li>{@code @DtoField} on a field in a type annotated
 * {@code @GenerateDto(mode = NONE)} is rejected — no DTOs are
 * generated, so the annotation has no effect and the silence
 * would mislead.</li>
 * </ul>
 *
 * {@snippet :
 * @GenerateStack
 * public record User(
 *     @Nullable UUID id,                                                 // auto: RESPONSE + PATCH_REQUEST
 *     @Version Long version,                                             // auto: RESPONSE + PATCH_REQUEST
 *     @NotBlank String email,                                            // ALL
 *     @DtoField(writeOnly = true) @NotBlank String password,             // REQUEST + PATCH_REQUEST
 *     @DtoField(readOnly = true) BigDecimal lifetimeRevenue,            // RESPONSE only
 *     @DtoField(only = {
 *         DtoTarget.NONE
 *     }) int internalScoreCardKey,     // entity-only
 *     @DtoField(rename = "displayName", in = {
 *         DtoTarget.RESPONSE
 *     }) String fullName, @CreatedDate Instant createdAt                                     // auto: RESPONSE only
 *     ){
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateDto
 * @see    DtoTarget
 * @since  0.9.0
 */
@Target({
    ElementType.RECORD_COMPONENT, ElementType.FIELD
})
@Retention(RetentionPolicy.CLASS)
public @interface DtoField {

    /**
     * Explicit allow-list of DTOs that include this field.
     * Mutually exclusive with {@link #exclude()}.
     *
     * @return the DTO targets that include this field (default
     *         {@link DtoTarget#ALL})
     */
    DtoTarget[] only() default {
        DtoTarget.ALL
    };

    /**
     * Convenience deny-list of DTOs to exclude this field from.
     * Mutually exclusive with {@link #only()}.
     *
     * @return the DTO targets to exclude this field from
     */
    DtoTarget[] exclude() default {};

    /**
     * Shorthand for {@code only = RESPONSE}. The field appears
     * only in the response DTO — never on a write request, never
     * on a patch request.
     *
     * @return {@code true} to mark the field response-only
     */
    boolean readOnly() default false;

    /**
     * Shorthand for {@code exclude = RESPONSE}. The field appears
     * only on write requests (Request, PatchRequest) — never in
     * responses.
     *
     * @return {@code true} to mark the field write-only
     */
    boolean writeOnly() default false;

    /**
     * Renames the field in the DTOs scoped by {@link #in()}.
     * Empty means no rename. Useful when the domain-side name
     * differs from the public API name.
     *
     * @return the rename target, or empty string for no rename
     */
    String rename() default "";

    /**
     * DTO scope for {@link #rename()}. Defaults to every DTO the
     * field appears in. Ignored when {@link #rename()} is empty.
     *
     * @return the DTO targets the rename applies to
     */
    DtoTarget[] in() default {
        DtoTarget.ALL
    };
}
