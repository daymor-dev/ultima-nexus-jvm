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
 * Per-field authorization and masking for generated DTOs.
 *
 * <p>
 * On a record component or field, this annotation gates which
 * roles may see the field on response DTOs and which roles may
 * supply the field on request DTOs. Unauthorized reads either
 * remove the field from the response (the default
 * {@link MaskStrategy#EXCLUDE}) or replace its value with a
 * masked rendering (other {@link MaskStrategy} variants).
 * Unauthorized writes return HTTP 403 with an RFC 9457
 * ProblemDetail body when the request body explicitly populates
 * the field.
 * </p>
 *
 * <p>
 * <b>Field-level authorization is opt-in</b> at the type level:
 * {@code @RestrictedField} on a field is silent unless the
 * enclosing type carries {@link Secured} with
 * {@code fieldAccess = true}. The framework emits a compile-time
 * warning when a field carries {@code @RestrictedField} but the
 * type does not.
 * </p>
 *
 * <p>
 * Enforcement happens at the serializer boundary. For Jackson,
 * the framework registers a {@code ValueSerializerModifier} that
 * wraps every restricted property with a principal-conditional
 * decorator; on every write the decorator consults the
 * {@code SecurityContextAccessor} for the current principal and
 * either delegates to the underlying writer (authorised) or
 * applies the configured {@link MaskStrategy} (unauthorised). For
 * write guards, a sibling {@code ValueDeserializerModifier} wraps
 * every restricted property with a guard that throws
 * {@code RestrictedFieldWriteException} (mapped to HTTP 403) when
 * an unauthorised principal supplies a value. The per-entity
 * registry that drives both hooks is generated as a
 * {@code @Component}-annotated
 * {@code RestrictedFieldRegistryContribution} bean alongside the
 * DTO records.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Secured(readRoles = "USER", fieldAccess = true)
 * public record Employee(
 *     @Nullable UUID id, String name, @RestrictedField(roles = "ADMIN", mask = MaskStrategy.LAST_FOUR) String taxId,
 *     @RestrictedField(roles = "PAYROLL", onRead = true, onWrite = false) BigDecimal salary) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Secured
 * @see    MaskStrategy
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface RestrictedField {

    /**
     * Roles allowed to see (or write) this field.
     *
     * <p>
     * A principal with any role in this list passes the read
     * (when {@link #onRead()} is {@code true}) and write
     * (when {@link #onWrite()} is {@code true}) gate; a
     * principal without any of them is masked on read and
     * rejected with 403 on write.
     * </p>
     *
     * @return the role names
     */
    String[] roles();

    /**
     * Whether the restriction applies on read (response DTO).
     *
     * @return {@code true} (default) to apply the mask on
     *         response DTOs
     */
    boolean onRead() default true;

    /**
     * Whether the restriction applies on write (request /
     * patch-request DTOs).
     *
     * @return {@code true} (default) to reject writes from
     *         unauthorized principals with HTTP 403
     */
    boolean onWrite() default true;

    /**
     * Built-in masking strategy applied on unauthorized reads.
     * Ignored when {@link #custom()} is set to anything other
     * than the {@link MaskFunction.None} sentinel.
     *
     * <p>
     * Defaults to {@link MaskStrategy#EXCLUDE} (field absent
     * from the response). See {@link MaskStrategy} for the
     * partial-redaction variants.
     * </p>
     *
     * @return the masking strategy
     */
    MaskStrategy mask() default MaskStrategy.EXCLUDE;

    /**
     * Opt-in escape hatch for user-supplied masking. When set to a
     * concrete {@link MaskFunction} implementation, the framework
     * instantiates it (no-arg constructor) and uses it instead of
     * {@link #mask()} on unauthorized reads. Defaults to
     * {@link MaskFunction.None} (use the enum).
     *
     * @return the custom function class, or
     *         {@link MaskFunction.None} to use {@link #mask()}
     */
    Class<? extends MaskFunction> custom() default MaskFunction.None.class;
}
