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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * Builds JPA relationship fields for generated entity classes.
 *
 * <p>
 * This helper generates the correct JPA annotations
 * ({@code @ManyToOne}, {@code @OneToMany}, {@code @JoinColumn},
 * etc.) based on the {@link RelationshipDescriptor} attached to
 * a {@link PropertyDescriptor}. It enforces best practices:
 * </p>
 * <ul>
 * <li>{@code FetchType.LAZY} on all relationships.</li>
 * <li>{@code @JoinColumn} with auto-derived column names on
 * the owning side.</li>
 * <li>Safe cascade defaults ({@code PERSIST} + {@code MERGE}
 * on {@code @OneToMany}).</li>
 * </ul>
 *
 * {@snippet :
 *
 * FieldSpec field = RelationshipFieldBuilder.build(property, Modifier.PRIVATE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RelationshipFieldBuilder {

    /** The JPA persistence package. */
    private static final String JPA = "jakarta.persistence";

    /** {@code @ManyToOne}. */
    private static final ClassName MANY_TO_ONE = ClassName.get(JPA, "ManyToOne");

    /** {@code @OneToMany}. */
    private static final ClassName ONE_TO_MANY = ClassName.get(JPA, "OneToMany");

    /** {@code @OneToOne}. */
    private static final ClassName ONE_TO_ONE = ClassName.get(JPA, "OneToOne");

    /** {@code @ManyToMany}. */
    private static final ClassName MANY_TO_MANY = ClassName.get(JPA, "ManyToMany");

    /** {@code java.util.Set} for collection fields. */
    private static final ClassName SET_TYPE = ClassName.get("java.util", "Set");

    /** {@code @JoinColumn}. */
    private static final ClassName JOIN_COLUMN = ClassName.get(JPA, "JoinColumn");

    /** {@code FetchType}. */
    private static final ClassName FETCH_TYPE = ClassName.get(JPA, "FetchType");

    /** {@code CascadeType}. */
    private static final ClassName CASCADE_TYPE = ClassName.get(JPA, "CascadeType");

    /** The annotation member {@code "fetch"}. */
    private static final String FETCH_MEMBER = "fetch";

    /** The annotation member {@code "mappedBy"}. */
    private static final String MAPPED_BY_MEMBER = "mappedBy";

    /** The annotation member {@code "orphanRemoval"}. */
    private static final String ORPHAN_REMOVAL_MEMBER = "orphanRemoval";

    /** The annotation member {@code "cascade"}. */
    private static final String CASCADE_MEMBER = "cascade";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The fetch type {@code LAZY}. */
    private static final String LAZY = "LAZY";

    /** The fetch type {@code EAGER} (for @SoftDelete targets). */
    private static final String EAGER = "EAGER";

    /** The format pattern {@code "$T.$L"}. */
    private static final String TYPE_LITERAL = "$T.$L";

    /** The boolean literal {@code "true"}. */
    private static final String TRUE_LITERAL = "true";

    private RelationshipFieldBuilder() {

    }

    /**
     * Builds a JPA-annotated field for a relationship property.
     *
     * {@snippet :
     *
     * FieldSpec field = RelationshipFieldBuilder.build(property, Modifier.PRIVATE);
     * }
     *
     * @param  property    the relationship property descriptor
     * @param  fieldAccess the field access modifier
     * @return             the generated field specification
     */
    public static FieldSpec build(final PropertyDescriptor property, final Modifier fieldAccess) {

        return buildBuilder(property, fieldAccess).build();
    }

    /**
     * Builds a relationship {@link FieldSpec.Builder} so the caller
     * can dispatch SPI hooks (e.g., vendor-specific join or fetch
     * annotations) before finalising.
     *
     * @param  property    the relationship property descriptor
     * @param  fieldAccess the field access modifier
     * @return             the field-spec builder
     */
    public static FieldSpec.Builder buildBuilder(final PropertyDescriptor property, final Modifier fieldAccess) {

        return buildBuilder(property, fieldAccess, "");
    }

    /**
     * Builds a relationship {@link FieldSpec.Builder}, naming the join
     * table of an owning {@code @ManyToMany} from the owning entity.
     *
     * <p>
     * A many-to-many without an explicit {@code joinTable} still gets a
     * generated intermediate join entity, mapped to
     * {@code <owner>_<target>}. Leaving the association unqualified lets
     * the persistence provider default to a different name, so one
     * logical link acquires two tables and only one of them is in the
     * generated schema. Naming it here keeps both mappings on one table.
     * </p>
     *
     * {@snippet :
     *
     * FieldSpec.Builder builder = RelationshipFieldBuilder.buildBuilder(property, Modifier.PRIVATE, "Track");
     * }
     *
     * @param  property        the relationship property descriptor.
     * @param  fieldAccess     the field access modifier.
     * @param  ownerSimpleName the owning entity's source simple name;
     *                         empty to leave the provider's default.
     * @return                 the field-spec builder.
     */
    public static FieldSpec.Builder buildBuilder(
        final PropertyDescriptor property, final Modifier fieldAccess, final String ownerSimpleName) {

        final RelationshipDescriptor rel = property.relationship();
        assert rel != null;

        final TypeName fieldType = resolveEntityType(rel);
        final FieldSpec.Builder builder = FieldSpec.builder(fieldType, property.fieldName(), fieldAccess);

        addAnnotation(builder, rel, ownerSimpleName);
        return builder;
    }

    /**
     * Resolves the entity type for the relationship field.
     *
     * <p>
     * Single references use the target entity type directly.
     * Collection relationships use {@code Set<TargetEntity>}.
     * </p>
     *
     * @param  rel the relationship descriptor
     * @return     the entity type for the field
     */
    private static TypeName resolveEntityType(final RelationshipDescriptor rel) {

        if (rel.isCollection()) {

            return ParameterizedTypeName.get(SET_TYPE, rel.targetEntityType());
        }
        return rel.targetEntityType();
    }

    private static void addAnnotation(
        final FieldSpec.Builder builder, final RelationshipDescriptor rel, final String ownerSimpleName) {

        switch (rel.type()) {

            case MANY_TO_ONE -> addManyToOne(builder, rel);
            case ONE_TO_MANY -> addOneToMany(builder, rel);
            case ONE_TO_ONE -> addOneToOne(builder, rel);
            case MANY_TO_MANY -> addManyToMany(builder, rel, ownerSimpleName);

            default -> throw new IllegalArgumentException("Unexpected type: " + rel.type());
        }
    }

    private static void addManyToOne(final FieldSpec.Builder builder, final RelationshipDescriptor rel) {

        final String fetchType = resolveFetchType(rel);
        builder.addAnnotation(
            AnnotationSpec.builder(MANY_TO_ONE).addMember(FETCH_MEMBER, TYPE_LITERAL, FETCH_TYPE, fetchType).build());

        builder.addAnnotation(
            AnnotationSpec.builder(JOIN_COLUMN).addMember(NAME_MEMBER, "$S", resolveJoinColumn(rel)).build());
    }

    private static void addOneToMany(final FieldSpec.Builder builder, final RelationshipDescriptor rel) {

        final AnnotationSpec.Builder ann = AnnotationSpec.builder(ONE_TO_MANY);

        if (!rel.mappedBy().isEmpty()) {

            ann.addMember(MAPPED_BY_MEMBER, "$S", rel.mappedBy());
        }

        addCascade(ann, rel);

        if (rel.orphanRemoval()) {

            ann.addMember(ORPHAN_REMOVAL_MEMBER, TRUE_LITERAL);
        }
        builder.addAnnotation(ann.build());
    }

    private static void addOneToOne(final FieldSpec.Builder builder, final RelationshipDescriptor rel) {

        final String fetchType = resolveFetchType(rel);
        final AnnotationSpec.Builder ann
            = AnnotationSpec.builder(ONE_TO_ONE).addMember(FETCH_MEMBER, TYPE_LITERAL, FETCH_TYPE, fetchType);

        if (!rel.mappedBy().isEmpty()) {

            ann.addMember(MAPPED_BY_MEMBER, "$S", rel.mappedBy());
        }

        addCascade(ann, rel);

        if (rel.orphanRemoval()) {

            ann.addMember(ORPHAN_REMOVAL_MEMBER, TRUE_LITERAL);
        }
        builder.addAnnotation(ann.build());

        // The owning side holds the foreign key; naming it here keeps the mapping on the column the
        // migration creates, which a provider default (<field>_<target key>) would not always match.
        if (rel.mappedBy().isEmpty()) {

            builder.addAnnotation(
                AnnotationSpec.builder(JOIN_COLUMN).addMember(NAME_MEMBER, "$S", resolveJoinColumn(rel)).build());
        }
    }

    private static void addManyToMany(
        final FieldSpec.Builder builder, final RelationshipDescriptor rel, final String ownerSimpleName) {

        final AnnotationSpec.Builder ann = AnnotationSpec.builder(MANY_TO_MANY);

        if (!rel.mappedBy().isEmpty()) {

            ann.addMember(MAPPED_BY_MEMBER, "$S", rel.mappedBy());
        }

        addCascade(ann, rel);
        builder.addAnnotation(ann.build());

        final AnnotationSpec joinTable = JoinTableAnnotationFactory.build(rel, ownerSimpleName);

        if (joinTable != null) {

            builder.addAnnotation(joinTable);
        }
    }

    private static void addCascade(final AnnotationSpec.Builder ann, final RelationshipDescriptor rel) {

        for (final String cascade: rel.cascade()) {

            ann.addMember(CASCADE_MEMBER, TYPE_LITERAL, CASCADE_TYPE, cascade);
        }
    }

    /**
     * Resolves the JPA fetch type for a to-one relationship.
     *
     * <p>
     * Hibernate 7 (HHH-17463) forbids {@code LAZY} on to-one
     * associations when the target entity has
     * {@code @SoftDelete}. In that case, {@code EAGER} is
     * used instead.
     * </p>
     *
     * @param  rel the relationship descriptor
     * @return     {@code "LAZY"} or {@code "EAGER"}
     */
    private static String resolveFetchType(final RelationshipDescriptor rel) {

        if (rel.targetSoftDelete()) {

            return EAGER;
        }
        return LAZY;
    }

    private static String resolveJoinColumn(final RelationshipDescriptor rel) {

        if (!rel.joinColumn().isEmpty()) {

            return rel.joinColumn();
        }
        return rel.inverseFieldName() + "_id";
    }
}
