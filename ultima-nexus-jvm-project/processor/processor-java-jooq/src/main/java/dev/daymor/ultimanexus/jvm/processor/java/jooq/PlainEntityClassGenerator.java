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

package dev.daymor.ultimanexus.jvm.processor.java.jooq;

import java.io.Serial;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.PlainPojoEntityEmitter;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalAuditFields;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SerialVersionUidGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

/**
 * Generates the {@code {Entity}Entity} class for a jOOQ-persisted entity
 * as a plain Lombok-style POJO — no JPA mapping annotations and plain
 * identity methods — so the table is owned solely by the generated jOOQ
 * adapter and no second ORM manages it.
 *
 * <p>
 * This keeps jOOQ entity emission fully separate from the JPA processor:
 * a {@code @PersistJooq} entity is shaped here, against the framework's
 * neutral {@link EntityMetadata}, while a {@code @PersistJpa} entity is
 * shaped by the JPA processor's mapping-aware generator. The generated
 * class still implements {@code Identifiable} and carries the same id and
 * scalar fields, builder, getters, {@code equals} / {@code hashCode} /
 * {@code compareTo}, and {@code toString} shape the rest of the framework
 * expects — it simply omits the {@code @Entity} / {@code @Table} /
 * {@code @Column} / {@code @Id} annotations and the Hibernate-proxy-aware
 * identity methods that only make sense under JPA.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new PlainEntityClassGenerator(metadata, "proc.Name").generate();
 *
 * // Produces:
 * // @Generated("proc.Name")
 * // public class AccountEntity implements Identifiable<UUID> {
 * //     @Nullable private UUID id;
 * //     @Nullable private String reference;
 * //     // no-arg + all-args constructors, builder(), toBuilder(), getters,
 * //     // plain equals/hashCode/compareTo, toString, nested Builder
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityMetadata
 * @since  0.9.0
 */
public final class PlainEntityClassGenerator {

    /** The serial-version-uid field name. */
    private static final String SERIAL_VERSION_UID = "serialVersionUID";

    /** The id field name. */
    private static final String ID_FIELD = PlainPojoEntityEmitter.ID_FIELD;

    /** The standard indent string for generated files. */
    private static final String INDENT = "    ";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** {@code java.util.Set}, the collection an association field uses. */
    private static final ClassName SET_TYPE = ClassName.get("java.util", "Set");

    /** Entity metadata supplying names, id type, and scalar properties. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Annotations a serializer needs stamped on the entity. */
    private final List<AnnotationSpec> serializerAnnotations;

    /** The plain identity-method builder (no Hibernate-proxy awareness). */
    private final DefaultIdentityMethodBuilder identityMethodBuilder = new DefaultIdentityMethodBuilder();

    /**
     * Creates a generator for the entity's plain-POJO class.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public PlainEntityClassGenerator(final EntityMetadata entityMetadata, final String processor) {

        this(entityMetadata, processor, List.of());
    }

    /**
     * Creates a generator that also stamps the supplied serializer
     * annotations on the entity.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the processor name for {@code @Generated}.
     * @param serializer     annotations a serializer needs on the entity,
     *                       possibly empty.
     */
    public PlainEntityClassGenerator(
        final EntityMetadata entityMetadata, final String processor, final List<AnnotationSpec> serializer) {

        this.serializerAnnotations = List.copyOf(serializer);

        this.metadata = entityMetadata;
        this.processorName = processor;
    }

    /**
     * Generates the plain-POJO entity class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();
        final List<PropertyDescriptor> scalars = RelationalAuditFields.appendTo(metadata, scalarProperties());
        final List<PropertyDescriptor> stored = RelationalAuditFields.appendTo(metadata, storedProperties());
        final ParameterizedTypeName identifiableType
            = ParameterizedTypeName.get(ProcessorClassNames.IDENTIFIABLE, idType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(entityType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(identifiableType)
            .addAnnotation(generatedAnnotation())
            .addAnnotations(serializerAnnotations);

        final long serialVersionUid = SerialVersionUidGenerator.compute(entityType.canonicalName(), idType, scalars);
        builder.addField(
            FieldSpec.builder(long.class, SERIAL_VERSION_UID, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", serialVersionUid)
                .build());

        builder.addField(PlainPojoEntityEmitter.nullableField(idType, ID_FIELD));

        for (final PropertyDescriptor property: stored) {

            builder.addField(PlainPojoEntityEmitter.scalarField(property));
        }

        builder.addMethod(MethodSpec.constructorBuilder().build());
        builder.addMethod(PlainPojoEntityEmitter.allArgsConstructor(idType, stored));
        builder.addMethod(PlainPojoEntityEmitter.builderMethod(entityType));
        builder.addMethod(PlainPojoEntityEmitter.toBuilderMethod(entityType, stored));
        builder.addMethod(PlainPojoEntityEmitter.idGetter(idType));

        for (final PropertyDescriptor property: stored) {

            builder.addMethod(PlainPojoEntityEmitter.scalarGetter(property));
        }
        addMutators(builder, stored);

        builder.addMethod(identityMethodBuilder.buildEquals())
            .addMethod(identityMethodBuilder.buildHashCode())
            .addMethod(identityMethodBuilder.buildCompareTo(identifiableType));
        builder.addMethod(ToStringMethodBuilder.build(entityType.simpleName(), ID_FIELD, idType, scalars));
        builder.addType(PlainPojoEntityEmitter.builderType(entityType, idType, stored));

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * Adds a setter per scalar and to-one field when the entity is bridged to
     * its domain type by a generated mapper.
     *
     * <p>
     * That mapper's in-place {@code patch} method writes the patched fields
     * onto an existing entity, which it can only do through setters — the
     * same reason the JPA entity carries them in that topology. An entity
     * that is its own domain type needs none and stays getter-only. A
     * collection is never set: it is written through its own link surface.
     * </p>
     *
     * @param builder the entity under construction.
     * @param stored  the fields the entity holds.
     */
    private void addMutators(final TypeSpec.Builder builder, final List<PropertyDescriptor> stored) {

        if (metadata.naming().dtoTypology().isSame()) {

            return;
        }

        for (final PropertyDescriptor property: stored) {

            if (!property.isRelationship() || property.relationship().isToOne()) {

                builder.addMethod(MethodSpec.methodBuilder(GetterNames.toSetterName(property.fieldName()))
                    .addModifiers(Modifier.PUBLIC)
                    .addParameter(ParameterSpec.builder(property.type(), property.fieldName())
                        .addModifiers(Modifier.FINAL)
                        .build())
                    .addStatement("this.$N = $N", property.fieldName(), property.fieldName())
                    .build());
            }
        }
    }

    private List<PropertyDescriptor> scalarProperties() {

        return metadata.properties().stream().filter(p -> !p.isRelationship()).toList();
    }

    /**
     * Returns every property the entity holds a field for — the scalars
     * plus the relationships.
     *
     * <p>
     * jOOQ maps only the scalars off a row, but the relationships still
     * need somewhere to live: the adapter loads them in a second query and
     * sets them on the entity, and the mappers read them back out. Leaving
     * them off the entity would make an association unrepresentable.
     * </p>
     *
     * @return the scalar and relationship properties, in declaration
     *         order.
     */
    private List<PropertyDescriptor> storedProperties() {

        return metadata.properties().stream().map(PlainEntityClassGenerator::asEntityTyped).toList();
    }

    /**
     * Returns the type an association field holds — the related generated
     * entity, in a {@code Set} for a collection.
     *
     * @param  relationship the relationship being typed.
     * @return              the field type.
     */
    private static TypeName relationshipFieldType(final RelationshipDescriptor relationship) {

        if (relationship.isCollection()) {

            return ParameterizedTypeName.get(SET_TYPE, relationship.targetEntityType());
        }
        return relationship.targetEntityType();
    }

    /**
     * Retypes a relationship property to the generated entity type the
     * store actually holds.
     *
     * <p>
     * A property's declared type is the user's source class; the entity
     * graph is made of the generated entities, so an association field
     * must reference those. A scalar is unchanged.
     * </p>
     *
     * @param  property the declared property.
     * @return          the property as the entity holds it.
     */
    private static PropertyDescriptor asEntityTyped(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return property;
        }
        final RelationshipDescriptor relationship = property.relationship();
        return new PropertyDescriptor(property.fieldName(), relationshipFieldType(relationship), property.annotations(),
            property.isEnum(), property.isEmbeddable(), property.isAutoEmbeddable(), relationship);
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
    }
}
