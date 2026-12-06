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
 * Marks a field as personal data belonging to a data subject.
 *
 * <p>
 * A data-protection request is answered about a <em>person</em>, not about
 * a table: "everything you hold about me" spans every entity that
 * references them, and "delete everything about me" must reach all of it.
 * Marking the fields that carry personal data is what lets the framework
 * answer both — an aggregate export at
 * {@code GET /privacy/subjects/{id}/export} and an erasure at
 * {@code POST /privacy/subjects/{id}/erase}, resolved across the whole
 * reference graph rather than one entity at a time.
 * </p>
 *
 * <p>
 * The annotation is used at two levels. On a <em>field</em> it marks that
 * value as personal data — what an export returns and what an erasure
 * clears. On a <em>type</em>, with {@link #subject()} set to {@code true},
 * it marks the entity that <em>is</em> the data subject; every other entity
 * reaching that type through a relationship is then part of the subject's
 * graph automatically, with no per-entity wiring.
 * </p>
 *
 * <p>
 * Erasure clears the marked fields; every unmarked field is left untouched,
 * so a row keeps the non-identifying values that aggregates and referential
 * integrity depend on. Which of the three erasure strategies applies is
 * chosen per request, not here — see {@link ErasureStrategy}.
 * </p>
 *
 * {@snippet :
 * // The subject entity, and the fields that identify them.
 * @GenerateStack
 * @PersonalData(subject = true)
 * @PersistJpa
 * public record Customer(@Nullable UUID id, @PersonalData String email, @PersonalData String fullName, String country)
 *     implements Identifiable<UUID> {}
 * }
 *
 * {@snippet :
 * // A related entity: its own personal fields are erased with the subject's,
 * // while the order's business columns survive so revenue reporting still adds up.
 * @GenerateStack
 * @PersistJpa
 * public record Order(@Nullable UUID id, Customer customer, @PersonalData String deliveryAddress, BigDecimal total)
 *     implements Identifiable<UUID> {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ErasureStrategy
 * @see    RestrictedField
 * @see    GenerateStack
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface PersonalData {

    /**
     * Whether the annotated type is the data subject itself.
     *
     * <p>
     * Defaults to {@code false} — the annotation marks a personal-data
     * field. Set it to {@code true} on the entity that represents the
     * person a request is answered about (a {@code Customer}, a
     * {@code User}, a {@code Patient}). Exactly one entity per application
     * may be the subject; the reference graph leading to it is what the
     * framework traverses.
     * </p>
     *
     * <p>
     * Ignored when the annotation is placed on a field.
     * </p>
     *
     * @return {@code true} when the annotated type is the data subject
     */
    boolean subject() default false;

    /**
     * The value an anonymizing erasure writes in place of the field.
     *
     * <p>
     * Defaults to the empty string, which clears the field to
     * {@code null}. Supply a literal when the column cannot hold
     * {@code null} — a not-null constraint, or a value the application
     * still renders — for example {@code "[erased]"} for a display name.
     * The literal is converted to the field's type; a field whose type
     * cannot represent it fails at compile time rather than at erasure.
     * </p>
     *
     * <p>
     * Applies only to {@link ErasureStrategy#ANONYMIZE}. A hard delete
     * removes the row outright, and a crypto-shred destroys the key that
     * made the value readable, so neither writes a replacement.
     * </p>
     *
     * @return the anonymized replacement literal, or the empty string to
     *         clear the field
     */
    String anonymizedAs() default "";

    /**
     * Whether the field is encrypted at rest so a crypto-shred can erase
     * it.
     *
     * <p>
     * Defaults to {@code false}. Set it to {@code true} to store the field
     * under the subject's own encryption key, which makes
     * {@link ErasureStrategy#CRYPTO_SHRED} able to erase it: destroying
     * the key renders every value encrypted under it permanently
     * unreadable, without rewriting a single row.
     * </p>
     *
     * <p>
     * This is the strategy for data that cannot be rewritten in place —
     * an append-only ledger, a replicated table, a backup that has already
     * been taken. It costs a key lookup per read, so it is opt-in per
     * field rather than the default.
     * </p>
     *
     * @return {@code true} to store the field encrypted under the
     *         subject's key
     */
    boolean encrypted() default false;

    /**
     * The roles, besides the data subject themself, that may export and erase this subject's data.
     *
     * <p>
     * The generated routes {@code GET /privacy/subjects/{id}/export} and {@code POST /privacy/subjects/{id}/erase}
     * refuse by default: a caller who is not signed in is answered {@code 401}, and a signed-in caller who is neither
     * the subject (their principal identifier equals the {@code {id}} in the path) nor holds one of these roles is
     * answered {@code 403}. The default is empty, so only the subject can reach their own data until the application
     * names the roles that act for others — typically {@code {"ADMIN"}} or a data-protection officer's role.
     * </p>
     *
     * <p>
     * An application whose rule is not "the subject, or one of these roles" declares its own
     * {@code SubjectAccessPolicy} bean, which replaces the default and receives these roles as input.
     * </p>
     *
     * <p>
     * Applies only to the type marked {@link #subject()}; ignored on a field.
     * </p>
     *
     * @return the role names admitted besides the subject, empty to admit only the subject
     */
    String[] accessRoles() default {};
}
