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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Shared field-selection helpers for the generated-test emitters.
 *
 * <p>
 * A <em>plain string body field</em> is a {@code String}-typed scalar
 * that is neither a JPA relationship nor folded into a nested
 * {@code @ValueObject} embeddable — i.e. a top-level mutable column
 * the generated tests can read, write, and assert against directly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmitterFields {

    /** FQN of the {@code @ValueObject} annotation — fields carrying it are folded into a nested embeddable. */
    private static final String VALUE_OBJECT_FQN = "dev.daymor.ultimanexus.jvm.annotation.ValueObject";

    /** FQN of the {@code @RestrictedField} annotation — fields carrying it may be read- or write-gated. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** FQN of the {@code @DtoField} annotation — fields carrying it may be read-only (response-only). */
    private static final String DTO_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoField";

    /** {@code @RestrictedField.onWrite} member name. */
    private static final String ON_WRITE_MEMBER = "onWrite";

    /** {@code @DtoField.readOnly} member name. */
    private static final String READ_ONLY_MEMBER = "readOnly";

    /** The {@code true} boolean literal as rendered by JavaPoet in an annotation member. */
    private static final String TRUE_LITERAL = "true";

    /** The {@code false} boolean literal as rendered by JavaPoet in an annotation member. */
    private static final String FALSE_LITERAL = "false";

    private EmitterFields() {

        // Not instantiable
    }

    /**
     * Tests whether the property is a top-level scalar a fully authorised
     * caller can write in a request body: not a JPA relationship, not
     * folded into a {@code @ValueObject} embeddable, and not a server-owned
     * read-only {@code @DtoField}. A {@code @DtoField(readOnly = true)}
     * field is absent from the request shape entirely (response-only), so
     * a body carrying it is rejected with HTTP 400. The state field of a
     * {@code @StateMachine} is response-only the same way: the server sets
     * and keeps it, and only a transition changes it.
     *
     * <p>
     * A field write-gated by {@code @RestrictedField} IS writable here: the
     * generated suite's request client holds every role such a field
     * admits, so the happy path exercises a caller authorised for the whole
     * row — which a non-null write-gated column cannot be stored without. A
     * body for a caller holding none of those roles filters them out with
     * {@link #isWriteRestricted(PropertyDescriptor)}.
     * </p>
     *
     * {@snippet :
     *
     * boolean sampled = EmitterFields.isWritableBodyScalar(metadata, salary); // true
     * }
     *
     * @param  metadata the entity the body is for
     * @param  property the property descriptor
     * @return          {@code true} when it is a writable body scalar
     */
    public static boolean isWritableBodyScalar(final EntityMetadata metadata, final PropertyDescriptor property) {

        return !property.isRelationship()
            && !isValueObjectGrouped(property)
            && !isReadOnlyDtoField(property)
            && !metadata.stateMachine().isStateField(property.fieldName());
    }

    private static boolean isReadOnlyDtoField(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotation.type instanceof final ClassName className
                && DTO_FIELD_FQN.equals(className.toString())
                && memberIsTrue(annotation, READ_ONLY_MEMBER)) {

                return true;
            }
        }
        return false;
    }

    private static boolean memberIsTrue(final AnnotationSpec annotation, final String member) {

        for (final CodeBlock value: annotation.members.getOrDefault(member, List.of())) {

            if (TRUE_LITERAL.equals(value.toString())) {

                return true;
            }
        }
        return false;
    }

    /**
     * Tests whether {@code @RestrictedField} gates writes of the property,
     * so a caller holding none of its roles is refused with HTTP 403 when
     * it supplies a value. A field that opts out with {@code onWrite = false}
     * is read-gated only — masked or hidden on the response, yet writable by
     * any caller.
     *
     * {@snippet :
     *
     * boolean gated = EmitterFields.isWriteRestricted(salary); // true
     * }
     *
     * @param  property the property descriptor
     * @return          {@code true} when only a role holder may write it
     */
    public static boolean isWriteRestricted(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotation.type instanceof final ClassName className
                && RESTRICTED_FIELD_FQN.equals(className.toString())
                && appliesOnWrite(annotation)) {

                return true;
            }
        }
        return false;
    }

    // @RestrictedField.onWrite defaults to true, so an absent member still gates the write.
    private static boolean appliesOnWrite(final AnnotationSpec annotation) {

        final List<CodeBlock> members = annotation.members.getOrDefault(ON_WRITE_MEMBER, List.of());
        return members.isEmpty() || !FALSE_LITERAL.equals(members.get(0).toString());
    }

    /**
     * Returns the name of the first plain string scalar on the entity,
     * or {@code null} when none exists.
     *
     * @param  metadata the entity metadata
     * @return          the field name, or {@code null}
     */
    public static @Nullable String firstPlainStringField(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isPlainStringBodyField(property)
                && isWritableBodyScalar(metadata, property)
                && !isOwnerProperty(metadata, property)) {

                return property.fieldName();
            }
        }
        return null;
    }

    /**
     * Tests whether the property holds the row's owner under {@code @OwnedBy}.
     *
     * <p>
     * The owner is decided by the server from the caller, so a generated test must never pick it as the field it
     * mutates, filters on or projects: patching it to a sampled value is refused, and every seeded row carries the
     * same owner, so no filter on it can tell rows apart.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  property the property to test
     * @return          {@code true} when it is the owner property
     */
    public static boolean isOwnerProperty(final EntityMetadata metadata, final PropertyDescriptor property) {

        return metadata.owned() && metadata.ownership().ownerProperty().equals(property.fieldName());
    }

    /**
     * Returns the name of the first plain string scalar the generated
     * tests may freely mutate, or {@code null} when none exists.
     *
     * <p>
     * This excludes any business-key field: a business key is mapped as an
     * immutable Hibernate {@code @NaturalId}, so a patch or update that
     * replaces it fails at flush with an "immutable natural identifier was
     * altered" error. Sort anchors may still use {@link #firstPlainStringField}
     * (reading a business key is fine); only mutation must avoid it.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          the mutable field name, or {@code null}
     */
    public static @Nullable String firstMutableStringField(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isPlainStringBodyField(property)
                && isWritableBodyScalar(metadata, property)
                && !isOwnerProperty(metadata, property)
                && !isBusinessKey(metadata, property.fieldName())) {

                return property.fieldName();
            }
        }
        return null;
    }

    private static boolean isBusinessKey(final EntityMetadata metadata, final String fieldName) {

        for (final BusinessKeyField.Component component: metadata.businessKey().components()) {

            if (component.fieldName().equals(fieldName)) {

                return true;
            }
        }
        return false;
    }

    /**
     * Tests whether the property is a top-level {@code String} scalar
     * usable directly in a request body, sort directive, or mutation.
     *
     * @param  property the property descriptor
     * @return          {@code true} when it is a plain string field
     */
    public static boolean isPlainStringBodyField(final PropertyDescriptor property) {

        return ClassName.get(String.class).equals(property.type())
            && !property.isRelationship()
            && !isValueObjectGrouped(property);
    }

    private static boolean isValueObjectGrouped(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotation.type instanceof final ClassName className && VALUE_OBJECT_FQN.equals(className.toString())) {

                return true;
            }
        }
        return false;
    }
}
