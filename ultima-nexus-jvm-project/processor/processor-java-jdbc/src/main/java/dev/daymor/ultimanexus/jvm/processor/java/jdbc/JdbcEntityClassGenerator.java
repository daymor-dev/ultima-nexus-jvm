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

package dev.daymor.ultimanexus.jvm.processor.java.jdbc;

import java.io.Serial;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.PlainPojoEntityEmitter;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalAuditFields;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalVersionField;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SerialVersionUidGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

/**
 * Generates the {@code {Entity}Entity} class for a Spring Data
 * JDBC-persisted entity as a plain Lombok-style POJO carrying Spring
 * Data's relational mapping annotations, so {@code JdbcAggregateTemplate}
 * maps the table without an ORM.
 *
 * <p>
 * This keeps blocking non-ORM entity emission fully separate from the JPA
 * processor: a {@code @PersistJdbc} entity is shaped here, against the
 * framework's neutral {@link EntityMetadata}, while a {@code @PersistJpa}
 * entity is shaped by the JPA processor's mapping-aware generator. The
 * generated class still implements {@code Identifiable} and carries the
 * same id and scalar fields, builder, getters, plain
 * {@code equals} / {@code hashCode} / {@code compareTo}, and
 * {@code toString} shape the rest of the framework expects — but never the
 * JPA {@code @Entity} mapping or the Hibernate-proxy-aware identity methods
 * that only make sense under an ORM.
 * </p>
 *
 * <p>
 * The class is the exact blocking twin of the R2DBC generator's output:
 * Spring Data JDBC and Spring Data R2DBC read the same relational mapping
 * annotations, so both carry {@code @Table}, an {@code @Id} id field, and
 * {@code @Column} scalar fields with snake-case column names. The
 * difference is entirely in the adapter that reads them — a blocking
 * {@code JdbcAggregateTemplate} here, a reactive
 * {@code R2dbcEntityTemplate} there.
 * </p>
 *
 * <p>
 * {@code @Table} is emitted explicitly even though Spring Data JDBC's
 * default naming strategy would derive the same snake-case name: the
 * generated table name is also written into the generated migration, and
 * an application that installs its own {@code NamingStrategy} bean would
 * otherwise silently desynchronise the two.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new JdbcEntityClassGenerator(metadata, "proc.Name").generate();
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
public final class JdbcEntityClassGenerator {

    /** The serial-version-uid field name. */
    private static final String SERIAL_VERSION_UID = "serialVersionUID";

    /** The id field name. */
    private static final String ID_FIELD = PlainPojoEntityEmitter.ID_FIELD;

    /** The standard indent string for generated files. */
    private static final String INDENT = "    ";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The collection type an owned child collection is held in. */
    private static final ClassName SET_TYPE = ClassName.get(Set.class);

    /** Entity metadata supplying names, id type, and scalar properties. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The plain identity-method builder (no Hibernate-proxy awareness). */
    private final DefaultIdentityMethodBuilder identityMethodBuilder = new DefaultIdentityMethodBuilder();

    /**
     * Creates a generator for the entity's JDBC-mapped plain-POJO class.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public JdbcEntityClassGenerator(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
    }

    /**
     * Generates the JDBC-mapped plain-POJO entity class.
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

        final long serialVersionUid = SerialVersionUidGenerator.compute(entityType.canonicalName(), idType, scalars);
        builder.addField(
            FieldSpec.builder(long.class, SERIAL_VERSION_UID, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", serialVersionUid)
                .build());

        builder.addField(idField(idType));

        for (final PropertyDescriptor property: stored) {

            if (RelationalVersionField.isVersion(metadata, property)) {

                builder.addField(RelationalVersionField.field(property, JdbcClassNames.VERSION, JdbcClassNames.COLUMN));
            } else if (RelationalAuditFields.isAudit(metadata, property)) {

                builder.addField(
                    RelationalAuditFields.field(property, JdbcClassNames.COLUMN, JdbcClassNames.INSERT_ONLY_PROPERTY));
            } else {

                builder.addField(storedField(property));
            }
        }

        JdbcManagedFields.addFields(builder, metadata);

        builder.addMethod(MethodSpec.constructorBuilder().build());
        builder.addMethod(PlainPojoEntityEmitter.allArgsConstructor(idType, stored));
        builder.addMethod(PlainPojoEntityEmitter.builderMethod(entityType));
        builder.addMethod(PlainPojoEntityEmitter.toBuilderMethod(entityType, stored));
        builder.addMethod(PlainPojoEntityEmitter.idGetter(idType));

        for (final PropertyDescriptor property: stored) {

            builder.addMethod(PlainPojoEntityEmitter.scalarGetter(property));
        }

        JdbcManagedFields.addAccessors(builder, metadata);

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

    // The version and the audit properties belong to the framework, not to the declared model: they follow the
    // declared properties, and the entity owns them.
    private List<PropertyDescriptor> managed(final List<PropertyDescriptor> declared) {

        return RelationalAuditFields.appendTo(metadata, RelationalVersionField.appendTo(metadata, declared));
    }

    private FieldSpec idField(final TypeName idType) {

        return FieldSpec.builder(idType, ID_FIELD, Modifier.PRIVATE)
            .addAnnotation(JdbcClassNames.ID)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    // A many-to-many is not part of the aggregate, so Spring Data JDBC maps no column or table for it. Its field
    // carries the members a write supplies (the generated adapter rewrites the join table from their ids), which is
    // also how the patch applier hands a patched collection to the model when the entity is its own domain type.
    private static FieldSpec storedField(final PropertyDescriptor property) {

        if (property.isRelationship() && property.relationship().type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

            return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
                .addAnnotation(JdbcClassNames.TRANSIENT)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .build();
        }

        if (property.isRelationship() && property.relationship().isCollection()) {

            return mappedCollectionField(property);
        }
        return columnField(property);
    }

    // An owned child collection is written back by the parent's aggregate save, and Spring Data
    // JDBC finds those rows through a back-reference column on the child table rather than a column
    // on this one. The column name is stated explicitly because the generated migration writes the
    // same name, and the library's default derivation would silently diverge from it.
    private static FieldSpec mappedCollectionField(final PropertyDescriptor property) {

        return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
            .addAnnotation(AnnotationSpec.builder(JdbcClassNames.MAPPED_COLLECTION)
                .addMember("idColumn", "$S", backReferenceColumn(property))
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static String backReferenceColumn(final PropertyDescriptor property) {

        final String joinColumn = property.relationship().joinColumn();

        if (!joinColumn.isEmpty()) {

            return joinColumn;
        }
        return NamingConventions.toSnakeCase(property.relationship().inverseFieldName()) + "_id";
    }

    private static FieldSpec columnField(final PropertyDescriptor property) {

        return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
            .addAnnotation(columnAnnotation(property))
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addAnnotations(AnnotationSpecs.beanValidation(property.annotations()))
            .build();
    }

    private static AnnotationSpec columnAnnotation(final PropertyDescriptor property) {

        return AnnotationSpec.builder(JdbcClassNames.COLUMN).addMember(VALUE, "$S", columnName(property)).build();
    }

    // A to-one association is stored as the referenced aggregate's id, and the generated migration
    // names that column <field>_id; mapping it as the bare field name would target a column the
    // schema never creates.
    private static String columnName(final PropertyDescriptor property) {

        if (property.isRelationship() && property.relationship().isToOne()) {

            return ForeignKeyColumns.of(property);
        }
        return NamingConventions.toSnakeCase(property.fieldName());
    }

    private List<PropertyDescriptor> scalarProperties() {

        return metadata.properties().stream().filter(p -> !p.isRelationship()).toList();
    }

    /**
     * Returns every property the entity holds, with each association
     * retyped to the shape Spring Data JDBC maps it as.
     *
     * @return the properties the entity stores.
     */
    private List<PropertyDescriptor> storedProperties() {

        final TypeName idType = metadata.boxedIdType();
        return metadata.properties().stream().map(property -> asMapped(property, idType)).toList();
    }

    /**
     * Retypes an association to the shape Spring Data JDBC maps.
     *
     * <p>
     * A to-one association crosses an aggregate boundary, which Spring
     * Data JDBC models as a typed id rather than an object reference, so
     * the field becomes an {@code AggregateReference}. An owned collection
     * stays a {@code Set} of the generated child entity. A many-to-many is
     * not part of either aggregate — it lives in its own join table the
     * generated adapter rewrites — so it is held as a {@code Set} of the
     * related entity in a transient field.
     * </p>
     *
     * @param  property the declared property.
     * @param  idType   the boxed id type the referenced aggregate is keyed
     *                  by.
     * @return          the property as the entity holds it.
     */
    private static PropertyDescriptor asMapped(final PropertyDescriptor property, final TypeName idType) {

        if (!property.isRelationship()) {

            return property;
        }
        final RelationshipDescriptor relationship = property.relationship();

        return new PropertyDescriptor(property.fieldName(), mappedFieldType(relationship, idType),
            property.annotations(), property.isEnum(), property.isEmbeddable(), property.isAutoEmbeddable(),
            relationship);
    }

    private static TypeName mappedFieldType(final RelationshipDescriptor relationship, final TypeName idType) {

        if (relationship.isCollection()) {

            return ParameterizedTypeName.get(SET_TYPE, relationship.targetEntityType());
        }
        return ParameterizedTypeName.get(JdbcClassNames.AGGREGATE_REFERENCE, relationship.targetEntityType(), idType);
    }

    private AnnotationSpec tableAnnotation() {

        return AnnotationSpec.builder(JdbcClassNames.TABLE)
            .addMember(VALUE, "$S", NamingConventions.toSnakeCase(metadata.entitySimpleName()).toLowerCase(Locale.ROOT))
            .build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
    }
}
