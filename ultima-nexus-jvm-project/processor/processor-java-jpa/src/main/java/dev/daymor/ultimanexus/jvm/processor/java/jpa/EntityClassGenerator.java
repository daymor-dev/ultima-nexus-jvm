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

import java.io.Serial;
import java.util.ArrayList;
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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.BuilderGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SerialVersionUidGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;

/**
 * Generates a complete JPA entity {@link JavaFile} from resolved
 * metadata.
 *
 * <p>
 * This class encapsulates all JPA-specific code generation logic:
 * the {@code @Entity} / {@code @Id} / {@code @GeneratedValue} /
 * {@code @Column} / {@code @Enumerated} / {@code @Version} /
 * {@code @SoftDelete} annotations, the id field, property fields,
 * getters, and identity methods. It is intended to be instantiated
 * by {@link JpaGenerateEntityProcessor} for each annotated type.
 * </p>
 *
 * <p>
 * Property-level annotations are inferred automatically:
 * enum-typed properties receive
 * {@code @Enumerated(EnumType.STRING)}, non-nullable properties
 * receive {@code @Column(nullable = false)}, and a
 * {@code @Version} field is added when
 * {@link EntityGeneratorConfig#versioned()} is {@code true}, and
 * Hibernate's {@code @SoftDelete} is added when
 * {@link EntityGeneratorConfig#softDelete()} is {@code true}.
 * </p>
 *
 * {@snippet :
 *
 * EntityClassGenerator generator = new EntityClassGenerator(config);
 *
 * JavaFile javaFile = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.TooManyMethods"
})
public final class EntityClassGenerator {

    /** The inheritance strategy constant for no inheritance. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The inheritance strategy constant for mapped superclass. */
    private static final String INHERITANCE_MAPPED_SUPERCLASS = "MAPPED_SUPERCLASS";

    /** JPA {@code @EmbeddedId} annotation. */
    private static final ClassName EMBEDDED_ID = ClassName.get("jakarta.persistence", "EmbeddedId");

    /** {@code @JsonIgnore} for lazy relationship getters. */
    private static final ClassName JSON_IGNORE = ClassName.get("com.fasterxml.jackson.annotation", "JsonIgnore");

    /** The JavaPoet return statement pattern. */
    private static final String RETURN_STATEMENT = "return $L";

    /** The body of a generated property setter. */
    private static final String SETTER_ASSIGNMENT = "this.$N = $N";

    /** The standard indent string for generated files. */
    private static final String INDENT = "    ";

    /** The serial version UID field name. */
    private static final String SERIAL_VERSION_UID = "serialVersionUID";

    /**
     * The configuration for this generator.
     */
    private final EntityGeneratorConfig config;

    /**
     * Dispatcher that fans SPI hook invocations out to registered
     * extensions. Built from an empty registry by the single-arg
     * constructor so callers without vendor extensions get the
     * same generated entity as before the SPI existed.
     */
    private final ExtensionDispatcher dispatcher;

    /**
     * Diagnostic warnings collected during generation (for
     * example, {@code @Formula} used alongside a conflicting
     * business-key or embedded/enum type). The caller is expected
     * to surface these via the compiler's {@code Messager}.
     */
    private final List<String> collectedWarnings = new ArrayList<>();

    /**
     * Creates a new entity class generator from a configuration
     * with no SPI extensions. The extension dispatcher is bound to
     * an empty registry, so every SPI hook is a no-op.
     *
     * {@snippet :
     *
     * EntityClassGenerator generator = new EntityClassGenerator(config);
     * }
     *
     * @param config the generator configuration
     */
    public EntityClassGenerator(final EntityGeneratorConfig config) {

        this(config, ExtensionDispatcher.empty(config));
    }

    /**
     * Creates a new entity class generator with an explicit
     * extension dispatcher. Extension hooks are invoked at key
     * emission points alongside the hardcoded emission paths; when
     * the dispatcher is bound to an empty registry, output is
     * byte-identical to the single-argument constructor.
     *
     * {@snippet :
     *
     * EntityClassGenerator generator = new EntityClassGenerator(config, dispatcher);
     * }
     *
     * @param config     the generator configuration
     * @param dispatcher the SPI extension dispatcher, never
     *                   {@code null}
     */
    public EntityClassGenerator(final EntityGeneratorConfig config, final ExtensionDispatcher dispatcher) {

        this.config = config;
        this.dispatcher = dispatcher;
    }

    /**
     * Returns diagnostic warnings accumulated during the most
     * recent {@link #generate()} call. The list is never
     * {@code null}; each entry is a human-readable message
     * describing a suppressed, conflicting inference (for
     * example, {@code @Formula} placed on a
     * {@code @BusinessKey} field). Callers should surface these
     * via the annotation processor's {@code Messager} so the
     * warnings appear in the user's build output.
     *
     * @return an immutable view of the warnings
     */
    public List<String> warnings() {

        return List.copyOf(collectedWarnings);
    }

    /**
     * Generates the complete JPA entity as a {@link JavaFile}.
     *
     * {@snippet :
     *
     * JavaFile javaFile = generator.generate();
     * javaFile.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        if (config.hasParentEntity()) {

            return generateChildEntity();
        }
        return generateStandaloneEntity();
    }

    private JavaFile generateStandaloneEntity() {

        final TypeName idType = resolveIdType();
        TypeName boxedIdType = idType;

        if (idType.isPrimitive()) {

            boxedIdType = idType.box();
        }
        final ParameterizedTypeName identifiableType
            = ParameterizedTypeName.get(ClassName.get(Identifiable.class), boxedIdType);

        final List<PropertyDescriptor> entityProps = resolveEntityProperties(config.properties());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(config.entityClassName()).addModifiers(Modifier.PUBLIC);

        final SpecialFieldsContribution contribution = dispatcher.collectSpecialFields();

        EntityAnnotationBuilder.addClassAnnotations(builder, config, contribution.entityListeners());
        dispatcher.dispatchClassAnnotations(builder);
        addSuperType(builder, identifiableType);

        final ClassName entityType = ClassName.get(config.packageName(), config.entityClassName());
        final String qualifiedName = config.packageName() + "." + config.entityClassName();
        final long serialVersionUid = SerialVersionUidGenerator.compute(qualifiedName, idType, entityProps);

        builder.addField(
            FieldSpec.builder(long.class, SERIAL_VERSION_UID, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", serialVersionUid)
                .build());

        addIdField(builder);

        EntityAnnotationBuilder.addSpecialFields(builder, config);
        ExtensionDispatcher.applySpecialFields(builder, contribution);
        builder.addMethod(MethodSpec.constructorBuilder().build());

        for (final PropertyDescriptor property: entityProps) {

            builder.addField(buildPropertyField(property));
        }

        final List<PropertyDescriptor> builderProps
            = EntityAnnotationBuilder.buildBuilderProperties(entityProps, config, contribution.builderProperties());
        final boolean isInheritanceRoot = isInheritanceRoot();
        final BuilderGenerator builderGen;

        if (isInheritanceRoot) {

            builderGen = BuilderGenerator.parent(entityType, idType, builderProps);
        } else {

            builderGen = BuilderGenerator.flat(entityType, idType, builderProps);
        }
        builder.addMethod(builderGen.buildAllArgsConstructor())
            .addMethod(builderGen.buildBuilderMethod())
            .addMethod(builderGen.buildToBuilderMethod());

        addIdGetter(builder, idType);
        EntityAnnotationBuilder.addSpecialGetters(builder, config);
        ExtensionDispatcher.applySpecialGetters(builder, contribution);

        for (final PropertyDescriptor property: entityProps) {

            addPropertyGetter(builder, property);
            addPropertySetterIfMutable(builder, property);
        }

        builder.addMethod(config.identityMethodBuilder().buildEquals())
            .addMethod(config.identityMethodBuilder().buildHashCode())
            .addMethod(config.identityMethodBuilder().buildCompareTo(identifiableType));
        builder.addMethod(ToStringMethodBuilder.build(config.entityClassName(), "id", idType, entityProps));

        for (final TypeSpec builderType: builderGen.buildBuilderTypes()) {

            builder.addType(builderType);
        }

        return JavaFile.builder(config.packageName(), builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private JavaFile generateChildEntity() {

        final TypeName idType = config.idInfo().type();
        final List<PropertyDescriptor> entityProps = resolveEntityProperties(config.properties());
        final ClassName entityType = ClassName.get(config.packageName(), config.entityClassName());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(config.entityClassName()).addModifiers(Modifier.PUBLIC);

        EntityAnnotationBuilder.addChildClassAnnotations(builder, config);
        dispatcher.dispatchClassAnnotations(builder);
        builder.superclass(config.parentEntityType());

        final String qualifiedName = config.packageName() + "." + config.entityClassName();
        final long serialVersionUid
            = SerialVersionUidGenerator.compute(qualifiedName, config.parentEntityType(), entityProps);

        builder.addField(
            FieldSpec.builder(long.class, SERIAL_VERSION_UID, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", serialVersionUid)
                .build());

        builder.addMethod(MethodSpec.constructorBuilder().build());

        for (final PropertyDescriptor property: entityProps) {

            builder.addField(buildPropertyField(property));
        }

        final SpecialFieldsContribution contribution = dispatcher.collectSpecialFields();
        final List<PropertyDescriptor> parentBuilderProps = EntityAnnotationBuilder
            .buildBuilderProperties(config.parentProperties(), config, contribution.builderProperties());
        final BuilderGenerator builderGen = BuilderGenerator.child(entityType, idType,
            EntityAnnotationBuilder.buildBuilderProperties(entityProps, config, List.of()), config.parentEntityType(),
            parentBuilderProps);

        builder.addMethod(builderGen.buildChildAllArgsConstructor())
            .addMethod(builderGen.buildBuilderMethod())
            .addMethod(builderGen.buildToBuilderMethod());

        for (final PropertyDescriptor property: entityProps) {

            addPropertyGetter(builder, property);
        }
        final List<PropertyDescriptor> allChildProps
            = new ArrayList<>(config.parentProperties().size() + entityProps.size());
        allChildProps.addAll(config.parentProperties());
        allChildProps.addAll(entityProps);
        builder.addMethod(ToStringMethodBuilder.build(config.entityClassName(), "id", idType, allChildProps));

        for (final TypeSpec builderType: builderGen.buildBuilderTypes()) {

            builder.addType(builderType);
        }

        return JavaFile.builder(config.packageName(), builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private boolean isInheritanceRoot() {

        final String strategy = config.inheritanceStrategy();
        return !INHERITANCE_NONE.equals(strategy) && !INHERITANCE_MAPPED_SUPERCLASS.equals(strategy);
    }

    private boolean isParentEntity() {

        return !INHERITANCE_NONE.equals(config.inheritanceStrategy())
            && !INHERITANCE_MAPPED_SUPERCLASS.equals(config.inheritanceStrategy());
    }

    private void addSuperType(final TypeSpec.Builder builder, final ParameterizedTypeName identifiableType) {

        switch (config.sourceKind()) {

            case INTERFACE -> builder.addSuperinterface(config.sourceTypeName());

            case ABSTRACT_CLASS -> builder.superclass(config.sourceTypeName());

            case CONCRETE_CLASS, RECORD -> builder.addSuperinterface(identifiableType);

            default -> throw new IllegalArgumentException("Unexpected source kind: " + config.sourceKind());
        }
    }

    private FieldSpec buildPropertyField(final PropertyDescriptor property) {

        if (property.isRelationship()) {

            final FieldSpec.Builder builder = RelationshipFieldBuilder.buildBuilder(property, resolveFieldAccess(),
                config.sourceTypeName().simpleName());
            dispatcher.dispatchRelationshipField(builder, property);
            return builder.build();
        }

        if (config.jsonColumns().containsKey(property.fieldName())) {

            final FieldSpec.Builder builder = JsonColumnFieldBuilder.buildBuilder(property, resolveFieldAccess());
            dispatcher.dispatchScalarField(builder, property);
            return builder.build();
        }
        return buildScalarOrElementCollectionField(property);
    }

    private FieldSpec buildScalarOrElementCollectionField(final PropertyDescriptor property) {

        final ElementCollectionDescriptor elementCollection = config.elementCollections().get(property.fieldName());

        if (elementCollection != null) {

            return ElementCollectionFieldBuilder.build(property, elementCollection, config.tableName(),
                resolveFieldAccess());
        }
        final List<SchemaConfig.CheckConstraintDefinition> columnChecks;

        if (config.schemaConfig() == null) {

            columnChecks = List.of();
        } else {

            columnChecks = config.schemaConfig().checksForColumn(property.fieldName());
        }
        final BusinessKeyConfig businessKeys = config.businessKeyConfig();
        final boolean isBusinessKey = businessKeys != null && businessKeys.contains(property.fieldName());
        final boolean autoUnique = isBusinessKey
            && businessKeys.fieldNames().size() == 1
            && !TenantUniqueness.perTenant(config.tenantScope());
        final ScalarFieldOptions options = new ScalarFieldOptions(columnChecks, isBusinessKey, autoUnique,
            collectedWarnings, dispatcher::suppressesScalarInference);
        final PropertyDescriptor mapped = TenantUniqueness.mapped(property, config.tenantScope());
        final FieldSpec.Builder builder = ScalarFieldBuilder.buildBuilder(mapped, resolveFieldAccess(), options);
        dispatcher.dispatchScalarField(builder, mapped);
        return builder.build();
    }

    private Modifier resolveFieldAccess() {

        if (isParentEntity()) {

            return Modifier.PROTECTED;
        }
        return Modifier.PRIVATE;
    }

    private TypeName resolveIdType() {

        if (config.compositeKeyType() != null) {

            return config.compositeKeyType();
        }
        return config.idInfo().type();
    }

    private void addIdField(final TypeSpec.Builder builder) {

        if (config.compositeKeyType() != null) {

            final FieldSpec.Builder idField
                = FieldSpec.builder(config.compositeKeyType(), "id", resolveFieldAccess()).addAnnotation(EMBEDDED_ID);
            dispatcher.dispatchIdField(idField, config.compositeKeyType());
            builder.addField(idField.build());
        } else {

            final List<AnnotationSpec> idAnnotations
                = ElementInspector.collectAnnotations(config.idInfo().element(), config.excludedPackages());
            final FieldSpec.Builder idField = IdFieldBuilder.builder(config.idInfo().type(), idAnnotations,
                resolveFieldAccess(), config.idStrategyConfig());
            dispatcher.dispatchIdField(idField, config.idInfo().type());
            builder.addField(idField.build());
        }
    }

    private static void addIdGetter(final TypeSpec.Builder builder, final TypeName idType) {

        builder.addMethod(MethodSpec.methodBuilder("getId")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addStatement("return id")
            .build());
    }

    private void addPropertyGetter(final TypeSpec.Builder builder, final PropertyDescriptor property) {

        final String getterName = GetterNames.toGetterName(property.fieldName(), property.type());

        final MethodSpec.Builder getterBuilder
            = MethodSpec.methodBuilder(getterName).addModifiers(Modifier.PUBLIC).returns(property.type());

        if (config.sourceKind() != SourceKind.CONCRETE_CLASS && config.sourceKind() != SourceKind.RECORD) {

            getterBuilder.addAnnotation(Override.class);
        }

        if (property.isRelationship() && property.relationship().isLazy()) {

            getterBuilder.addAnnotation(JSON_IGNORE);
        }

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
                || AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.MASKED)) {

                continue;
            }
            getterBuilder.addAnnotation(annotation);
        }

        getterBuilder.addStatement(RETURN_STATEMENT, property.fieldName());
        builder.addMethod(getterBuilder.build());

        if (ToOneReferenceAccessors.isLazyToOne(property)) {

            ToOneReferenceAccessors.addTo(builder, property);
        }
    }

    // A to-one is set too: the persistence adapter writes the reference a domain model carries onto the
    // row by the related row's id, and a managed row can only take it through a setter. A collection is
    // never set here — it is written through its own link surface.
    private void addPropertySetterIfMutable(final TypeSpec.Builder builder, final PropertyDescriptor property) {

        if (!config.processing().emitMutableScalars()
            || property.isRelationship() && !property.relationship().isToOne()) {

            return;
        }
        final String fieldName = property.fieldName();
        final MethodSpec.Builder setter = MethodSpec.methodBuilder(GetterNames.toSetterName(fieldName));

        if (ToOneReferenceAccessors.isLazyToOne(property)) {

            setter.addAnnotation(JSON_IGNORE);
        }
        builder.addMethod(setter.addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(property.type(), fieldName).addModifiers(Modifier.FINAL).build())
            .addStatement(SETTER_ASSIGNMENT, fieldName, fieldName)
            .build());
    }

    private static List<PropertyDescriptor> resolveEntityProperties(final List<PropertyDescriptor> properties) {

        return properties.stream().map(EntityClassGenerator::resolveEntityType).toList();
    }

    private static PropertyDescriptor resolveEntityType(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return property;
        }
        final RelationshipDescriptor rel = property.relationship();
        final TypeName entityType;

        if (rel.isCollection()) {

            entityType = ParameterizedTypeName.get(ClassName.get("java.util", "Set"), rel.targetEntityType());
        } else {

            entityType = rel.targetEntityType();
        }
        return new PropertyDescriptor(property.fieldName(), entityType, property.annotations(), property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), rel);
    }
}
