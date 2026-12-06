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

package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.PlainPojoEntityEmitter;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalAuditFields;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalSoftDeleteField;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalVersionField;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SerialVersionUidGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

/**
 * Generates the {@code {Entity}Entity} class for an R2DBC-persisted entity
 * as a plain Lombok-style POJO carrying Spring Data R2DBC's mapping
 * annotations, so {@code R2dbcEntityTemplate} maps the table reactively
 * without an ORM.
 *
 * <p>
 * This keeps reactive entity emission fully separate from the JPA
 * processor: a {@code @PersistR2dbc} entity is shaped here, against the
 * framework's neutral {@link EntityMetadata}, while a {@code @PersistJpa}
 * entity is shaped by the JPA processor's mapping-aware generator. The
 * generated class still implements {@code Identifiable} and carries the
 * same id and scalar fields, builder, getters, plain
 * {@code equals} / {@code hashCode} / {@code compareTo}, and
 * {@code toString} shape the rest of the framework expects. It differs
 * from the jOOQ plain-POJO twin in one way: Spring Data R2DBC maps a POJO
 * by annotation rather than by a generated table, so the class carries
 * {@code @Table}, the id field carries {@code @Id}, and each scalar field
 * carries {@code @Column} with its snake-case column name — but never the
 * JPA {@code @Entity} mapping or the Hibernate-proxy-aware identity methods
 * that only make sense under an ORM.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new R2dbcEntityClassGenerator(metadata, "proc.Name").generate();
 *
 * // Produces:
 * // @Generated("proc.Name")
 * // @Table("account")
 * // public class AccountEntity implements Identifiable<UUID> {
 * //     @Id @Nullable private UUID id;
 * //     @Column("reference") @Nullable private String reference;
 * //     // no-arg + all-args constructors, builder(), toBuilder(), getters,
 * //     // plain equals/hashCode/compareTo, toString, nested Builder
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityMetadata
 * @since  0.9.0
 */
public final class R2dbcEntityClassGenerator {

    /** The serial-version-uid field name. */
    private static final String SERIAL_VERSION_UID = "serialVersionUID";

    /** The id field name. */
    private static final String ID_FIELD = PlainPojoEntityEmitter.ID_FIELD;

    /** The standard indent string for generated files. */
    private static final String INDENT = "    ";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata supplying names, id type, and scalar properties. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The plain identity-method builder (no Hibernate-proxy awareness). */
    private final DefaultIdentityMethodBuilder identityMethodBuilder = new DefaultIdentityMethodBuilder();

    /** Caller-supplied class-level annotations added verbatim to the generated entity. */
    private final List<AnnotationSpec> extraClassAnnotations;

    /**
     * Creates a generator for the entity's R2DBC-mapped plain-POJO class.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public R2dbcEntityClassGenerator(final EntityMetadata entityMetadata, final String processor) {

        this(entityMetadata, processor, List.of());
    }

    /**
     * Creates a generator that also stamps the given class-level
     * annotations onto the generated entity.
     *
     * <p>
     * The reactive stack carries the entity as its own wire type, so a
     * serializer that resolves converters at compile time needs its marker
     * on the entity rather than on a DTO. The annotations are resolved by
     * the caller, which owns the classpath probe; this generator stays
     * vendor-neutral and adds whatever it is handed.
     * </p>
     *
     * @param entityMetadata   the entity metadata.
     * @param processor        the canonical processor name written to
     *                         {@code @Generated}.
     * @param classAnnotations the class-level annotations to add.
     */
    public R2dbcEntityClassGenerator(
        final EntityMetadata entityMetadata, final String processor, final List<AnnotationSpec> classAnnotations) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.extraClassAnnotations = List.copyOf(classAnnotations);
    }

    /**
     * Generates the R2DBC-mapped plain-POJO entity class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName entityType = metadata.entityTypeName();
        final TypeName idType = metadata.boxedIdType();
        final List<PropertyDescriptor> scalars = managed(scalarProperties());
        final List<PropertyDescriptor> stored = managed(storedProperties());
        final ParameterizedTypeName identifiableType
            = ParameterizedTypeName.get(ProcessorClassNames.IDENTIFIABLE, idType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(entityType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(identifiableType)
            .addAnnotation(generatedAnnotation())
            .addAnnotation(tableAnnotation());

        extraClassAnnotations.forEach(builder::addAnnotation);

        final long serialVersionUid = SerialVersionUidGenerator.compute(entityType.canonicalName(), idType, scalars);
        builder.addField(
            FieldSpec.builder(long.class, SERIAL_VERSION_UID, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", serialVersionUid)
                .build());

        addFields(builder, idType, stored);

        final R2dbcEntityConstructors constructors
            = new R2dbcEntityConstructors(!extraClassAnnotations.isEmpty(), scalars.size() != stored.size());
        builder.addMethod(constructors.noArg());
        builder.addMethod(R2dbcReferenceKeys.withDerivedKeys(metadata, constructors.allArgs(idType, stored)));
        final MethodSpec mapped = constructors.persistence(idType, mappedProperties(scalars, idType));

        if (mapped != null) {

            builder.addMethod(mapped);
        }
        builder.addMethod(PlainPojoEntityEmitter.builderMethod(entityType));
        builder.addMethod(PlainPojoEntityEmitter.toBuilderMethod(entityType, stored));
        builder.addMethod(PlainPojoEntityEmitter.idGetter(idType));

        addAccessors(builder, idType, stored);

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

    private
        void addFields(final TypeSpec.Builder builder, final TypeName idType, final List<PropertyDescriptor> stored) {

        builder.addField(idField(idType));

        for (final PropertyDescriptor property: stored) {

            builder.addField(fieldOf(property));
        }

        if (metadata.softDelete()) {

            builder.addField(
                RelationalSoftDeleteField.field(R2dbcClassNames.INSERT_ONLY_PROPERTY, R2dbcClassNames.COLUMN));
        }

        // The tenant a row belongs to is written once, by the adapter, and stays out of the model: the adapter's
        // confined template finds the column through the marker and states it in every statement.
        if (metadata.tenantScope().emitsDiscriminatorColumn()) {

            builder.addField(RelationalTenantColumn.field(R2dbcClassNames.R2DBC_TENANT_COLUMN,
                R2dbcClassNames.INSERT_ONLY_PROPERTY, R2dbcClassNames.COLUMN));
        }

        for (final PropertyDescriptor reference: R2dbcReferenceKeys.references(metadata)) {

            builder.addField(R2dbcReferenceKeys.keyField(reference, idType));
        }
    }

    private void addAccessors(
        final TypeSpec.Builder builder, final TypeName idType, final List<PropertyDescriptor> stored) {

        for (final PropertyDescriptor property: stored) {

            builder.addMethod(PlainPojoEntityEmitter.scalarGetter(property));
        }

        if (metadata.softDelete()) {

            builder.addMethod(RelationalSoftDeleteField.accessor());
        }

        for (final PropertyDescriptor reference: R2dbcReferenceKeys.references(metadata)) {

            builder.addMethod(R2dbcReferenceKeys.keyAccessor(reference, idType));
        }
    }

    // The version and the audit properties belong to the framework, not to the declared model: they follow the
    // declared properties, and the entity owns them.
    private List<PropertyDescriptor> managed(final List<PropertyDescriptor> declared) {

        return RelationalAuditFields.appendTo(metadata, RelationalVersionField.appendTo(metadata, declared));
    }

    private FieldSpec fieldOf(final PropertyDescriptor property) {

        if (RelationalVersionField.isVersion(metadata, property)) {

            return RelationalVersionField.field(property, R2dbcClassNames.VERSION, R2dbcClassNames.COLUMN);
        }

        if (RelationalAuditFields.isAudit(metadata, property)) {

            return RelationalAuditFields.field(property, R2dbcClassNames.COLUMN, R2dbcClassNames.INSERT_ONLY_PROPERTY);
        }
        return R2dbcEntityFields.storedField(property);
    }

    private FieldSpec idField(final TypeName idType) {

        return FieldSpec.builder(idType, ID_FIELD, Modifier.PRIVATE)
            .addAnnotation(R2dbcClassNames.ID)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private List<PropertyDescriptor> mappedProperties(final List<PropertyDescriptor> scalars, final TypeName idType) {

        final List<PropertyDescriptor> mapped = new ArrayList<>(scalars);
        mapped.addAll(R2dbcReferenceKeys.keyProperties(metadata, idType));
        return mapped;
    }

    private List<PropertyDescriptor> scalarProperties() {

        return metadata.properties().stream().filter(p -> !p.isRelationship()).toList();
    }

    /**
     * Returns every property the entity holds a field for — the scalars
     * plus the relationships.
     *
     * <p>
     * Spring Data R2DBC maps only the scalars off a row: it has no
     * association support of any kind, so a relationship never becomes a
     * column here. The field still has to exist, because the adapter loads
     * the related rows and sets them, and the mappers read them back out —
     * the same division the jOOQ backend uses. A to-one is additionally
     * marked transient so the mapping layer does not look for a column
     * behind it; its foreign key is mapped by a separate field.
     * </p>
     *
     * @return the scalar and relationship properties, in declaration order.
     */
    private List<PropertyDescriptor> storedProperties() {

        return metadata.properties().stream().map(R2dbcEntityFields::asEntityTyped).toList();
    }

    private AnnotationSpec tableAnnotation() {

        return AnnotationSpec.builder(R2dbcClassNames.TABLE)
            .addMember(VALUE, "$S", NamingConventions.toSnakeCase(metadata.entitySimpleName()).toLowerCase(Locale.ROOT))
            .build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
    }
}
