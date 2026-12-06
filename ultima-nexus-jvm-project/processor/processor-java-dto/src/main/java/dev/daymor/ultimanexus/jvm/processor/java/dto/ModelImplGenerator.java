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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.BuilderGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

/**
 * Generates an instantiable concrete domain class for user types
 * whose source kind is {@link SourceKind#INTERFACE},
 * {@link SourceKind#ABSTRACT_CLASS}, or {@link SourceKind#RECORD}.
 *
 * <p>
 * For an interface user type {@code Company}, this generator emits a
 * {@code CompanyModel implements Company} class. For an abstract
 * class user type {@code Company}, it emits a {@code CompanyModel
 * extends Company} class. For a plain {@code record} user type — one
 * that does not itself implement {@code Identifiable} — Java forbids
 * extending or implementing the record, so the generator emits a
 * <em>standalone</em> {@code CompanyModel implements Identifiable}
 * class with the record's component set, a hand-rolled builder, and
 * id-based identity methods. {@link SourceKind#CONCRETE_CLASS} is
 * rejected — a concrete class is already its own instantiable model.
 * </p>
 *
 * <p>
 * The generated class carries:
 * </p>
 * <ul>
 * <li>One {@code private final} field per declared property, using
 * the property name and type from
 * {@link PropertyDescriptor}.</li>
 * <li>An all-args public constructor binding every field.</li>
 * <li>One {@code public} getter per property, named
 * {@code get<Capitalized field name>}, that returns the field
 * value.</li>
 * <li>An {@code @Override} annotation on every getter so the JLS
 * verifies the method actually implements an interface method or
 * overrides an abstract-class method.</li>
 * <li>The {@code @Generated} marker so static-analysis tools can
 * identify the artifact.</li>
 * </ul>
 *
 * <p>
 * No mapper logic, no validation logic, no persistence logic — the
 * generated class is pure domain Java that mapper code can
 * instantiate via the all-args constructor.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> properties
 *     = SourcePropertyReader.extract(typeElement, "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable",
 *         Set.of("id"), Set.of("lombok"), EntityGenerationExtensions.empty());
 *
 * ClassName sourceTypeName = ClassName.get("com.example", "Company");
 *
 * ModelImplGenerator generator = new ModelImplGenerator("com.example", "CompanyModel", sourceTypeName,
 *     SourceKind.INTERFACE, properties, "com.example.processor.Proc");
 *
 * JavaFile javaFile = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ModelImplGenerator {

    /** The {@code return $N} JavaPoet statement template. */
    private static final String RETURN_FIELD = "return $N";

    /** The {@code this.$N = $N} JavaPoet statement template. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** The {@code getter} method-name prefix. */
    private static final String GET_PREFIX = "get";

    /** The identity field name carried by every {@code Identifiable} model. */
    private static final String ID_FIELD = "id";

    /** The serialization-version field name emitted on the standalone {@code Serializable} model. */
    private static final String SERIAL_VERSION_UID = "serialVersionUID";

    /** The package the generated class will live in. */
    private final String packageName;

    /** The simple name of the generated class (e.g. {@code CompanyModel}). */
    private final String generatedSimpleName;

    /** The fully qualified name of the user source type. */
    private final ClassName sourceTypeName;

    /** The source kind of the user type — must be INTERFACE or ABSTRACT_CLASS. */
    private final SourceKind sourceKind;

    /** Properties to mirror as fields + getters. */
    private final List<PropertyDescriptor> properties;

    /** The fully qualified name of the processor that generated this class. */
    private final String processorClassName;

    /**
     * Creates a new generator.
     *
     * @param packageName         the package the generated class will
     *                            live in
     * @param generatedSimpleName the simple name of the generated
     *                            class (e.g. {@code CompanyModel})
     * @param sourceTypeName      the {@link ClassName} of the user
     *                            source type
     * @param sourceKind          the source kind of the user type;
     *                            must be {@link SourceKind#INTERFACE}
     *                            or {@link SourceKind#ABSTRACT_CLASS}
     * @param properties          the properties to mirror as fields +
     *                            getters
     * @param processorClassName  the fully qualified name of the
     *                            processor that produced this class,
     *                            embedded in {@code @Generated}
     */
    public ModelImplGenerator(
        final String packageName, final String generatedSimpleName, final ClassName sourceTypeName,
        final SourceKind sourceKind, final List<PropertyDescriptor> properties, final String processorClassName) {

        if (sourceKind == SourceKind.CONCRETE_CLASS) {

            throw new IllegalArgumentException(
                "ModelImplGenerator does not support CONCRETE_CLASS source kinds — got " + sourceKind);
        }
        this.packageName = packageName;
        this.generatedSimpleName = generatedSimpleName;
        this.sourceTypeName = sourceTypeName;
        this.sourceKind = sourceKind;
        this.properties = List.copyOf(properties);
        this.processorClassName = processorClassName;
    }

    /**
     * Generates the {@link JavaFile} for the model-impl class.
     *
     * @return the generated {@link JavaFile}
     */
    public JavaFile generate() {

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(generatedSimpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember("value", "$S", processorClassName)
                .build());

        if (sourceKind == SourceKind.RECORD) {

            generateStandaloneModel(typeBuilder);
        } else {

            addSuperType(typeBuilder);
            addFields(typeBuilder);
            addConstructor(typeBuilder);
            addGetters(typeBuilder);
            addNaturalOrdering(typeBuilder);
        }

        return JavaFile.builder(packageName, typeBuilder.build()).skipJavaLangImports(true).build();
    }

    /**
     * Emits the standalone-model shape for a {@code RECORD} source.
     *
     * <p>
     * Java forbids {@code implements}-ing a record, so the model
     * cannot extend the user's type the way the interface /
     * abstract-class paths do. Instead it is a self-contained class
     * that directly implements {@link Identifiable}, mirroring the
     * record's component set as {@code private final} fields and
     * exposing them through a hand-rolled builder plus JavaBean
     * getters — so the framework's {@code Identifiable}-bounded
     * output ports and MapStruct's bean introspection both see a
     * conventional model. The user's record stays a spec-only
     * annotation carrier; this class is the runtime domain type.
     * </p>
     *
     * @param builder the class builder to populate.
     */
    private void generateStandaloneModel(final TypeSpec.Builder builder) {

        final PropertyDescriptor idProperty = idProperty();
        final TypeName idType = idProperty.type();
        final List<PropertyDescriptor> nonIdProperties
            = nonIdProperties().stream().map(ModelImplGenerator::asModelled).toList();
        final ParameterizedTypeName identifiableType = ParameterizedTypeName.get(DtoClassNames.IDENTIFIABLE, idType);
        final BuilderGenerator builderGen = BuilderGenerator.flat(generatedClassName(), idType, nonIdProperties);

        builder.addSuperinterface(identifiableType);

        builder.addField(
            FieldSpec.builder(TypeName.LONG, SERIAL_VERSION_UID, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("1L")
                .build());

        builder.addField(FieldSpec.builder(idType, ID_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());

        for (final PropertyDescriptor property: nonIdProperties) {

            builder.addField(
                FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE, Modifier.FINAL).build());
        }

        builder.addMethod(withSpecValidation(builderGen.buildAllArgsConstructor(), nonIdProperties))
            .addMethod(builderGen.buildBuilderMethod())
            .addMethod(builderGen.buildToBuilderMethod())
            .addMethod(toRecordMethod(nonIdProperties));

        builder.addMethod(MethodSpec.methodBuilder(GET_PREFIX + NamingConventions.capitalize(ID_FIELD))
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addStatement(RETURN_FIELD, ID_FIELD)
            .build());

        for (final PropertyDescriptor property: nonIdProperties) {

            addStandaloneGetter(builder, property);
        }

        final DefaultIdentityMethodBuilder identity = new DefaultIdentityMethodBuilder();
        builder.addMethod(identity.buildEquals())
            .addMethod(identity.buildHashCode())
            .addMethod(identity.buildCompareTo(identifiableType));

        for (final TypeSpec builderType: builderGen.buildBuilderTypes()) {

            builder.addType(builderType);
        }
    }

    private PropertyDescriptor idProperty() {

        return properties.stream()
            .filter(property -> ID_FIELD.equals(property.fieldName()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException(
                "RECORD model source must declare an 'id' component: " + sourceTypeName));
    }

    private List<PropertyDescriptor> nonIdProperties() {

        final List<PropertyDescriptor> nonId = new ArrayList<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            if (!ID_FIELD.equals(property.fieldName())) {

                nonId.add(property);
            }
        }

        return nonId;
    }

    /**
     * Rebuilds the all-args constructor with a leading
     * {@code new <SourceRecord>(args...)} invocation so the spec
     * record's canonical-constructor body runs at every model
     * construction. The resulting instance is intentionally
     * discarded — its sole purpose is to surface any
     * {@code IllegalArgumentException} the spec author put in the
     * record's compact constructor. When the spec declares no
     * compact constructor, the call is a cheap no-op.
     *
     * @param  original        the constructor built by
     *                         {@link BuilderGenerator#buildAllArgsConstructor()}
     * @param  nonIdProperties the non-id properties, in source
     *                         declaration order; combined with the
     *                         id parameter to form the spec record
     *                         constructor argument list
     * @return                 the rebuilt constructor
     */
    private MethodSpec withSpecValidation(final MethodSpec original, final List<PropertyDescriptor> nonIdProperties) {

        return MethodSpec.constructorBuilder()
            .addModifiers(original.modifiers)
            .addParameters(original.parameters)
            .addStatement("new $T($L)", sourceTypeName, SpecRecordArguments.of(ID_FIELD, nonIdProperties))
            .addCode(original.code)
            .build();
    }

    /**
     * Builds the {@code toRecord()} method returning the spec record this
     * model mirrors.
     *
     * <p>
     * A reference to another plain record is held as that record's model, so
     * handing the values back to the spec record converts each such reference
     * through its own {@code toRecord()}, element by element for a collection.
     * The same conversion is what lets the constructor run the spec record's
     * compact-constructor checks.
     * </p>
     *
     * @param  nonIdProperties the modelled non-id properties.
     * @return                 the method.
     */
    private MethodSpec toRecordMethod(final List<PropertyDescriptor> nonIdProperties) {

        return MethodSpec.methodBuilder("toRecord")
            .addModifiers(Modifier.PUBLIC)
            .returns(sourceTypeName)
            .addStatement("return new $T($L)", sourceTypeName, SpecRecordArguments.of(ID_FIELD, nonIdProperties))
            .build();
    }

    private static PropertyDescriptor asModelled(final PropertyDescriptor property) {

        return new PropertyDescriptor(property.fieldName(), DomainReferences.modelFieldType(property),
            property.annotations(), property.isEnum(), property.isEmbeddable(), property.isAutoEmbeddable(),
            property.relationship());
    }

    // A standalone getter names itself, so it follows JavaBeans: `is` for a primitive boolean, `get`
    // otherwise. The overriding getters below cannot choose — their names are fixed by the interface
    // they implement — which is why only this one routes through the shared helper.
    private static void addStandaloneGetter(final TypeSpec.Builder builder, final PropertyDescriptor property) {

        builder.addMethod(MethodSpec.methodBuilder(GetterNames.toGetterName(property.fieldName(), property.type()))
            .addModifiers(Modifier.PUBLIC)
            .returns(property.type())
            .addStatement(RETURN_FIELD, property.fieldName())
            .build());
    }

    /**
     * Returns the {@link ClassName} of the generated class.
     *
     * @return the fully qualified {@link ClassName}
     */
    public ClassName generatedClassName() {

        return ClassName.get(packageName, generatedSimpleName);
    }

    private void addSuperType(final TypeSpec.Builder builder) {

        if (sourceKind == SourceKind.INTERFACE) {

            builder.addSuperinterface(sourceTypeName);
        } else {

            builder.superclass(sourceTypeName);
        }
    }

    private void addFields(final TypeSpec.Builder builder) {

        for (final PropertyDescriptor property: properties) {

            builder.addField(
                FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE, Modifier.FINAL).build());
        }
    }

    private void addConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder ctor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final PropertyDescriptor property: properties) {

            ctor.addParameter(property.type(), property.fieldName());
            ctor.addStatement(FIELD_ASSIGN, property.fieldName(), property.fieldName());
        }
        builder.addMethod(ctor.build());
    }

    private void addGetters(final TypeSpec.Builder builder) {

        for (final PropertyDescriptor property: properties) {

            builder.addMethod(MethodSpec.methodBuilder(GET_PREFIX + NamingConventions.capitalize(property.fieldName()))
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(property.type())
                .addStatement(RETURN_FIELD, property.fieldName())
                .build());
        }
    }

    /**
     * Emits the natural ordering an identified contract requires.
     *
     * <p>
     * The identity interface extends {@link Comparable}, so a concrete
     * implementation of it must order by id; nulls sort first so an unsaved
     * instance has a defined position rather than throwing. A contract that
     * carries no id is not identified and needs no ordering.
     * </p>
     *
     * @param builder the type under construction
     */
    private void addNaturalOrdering(final TypeSpec.Builder builder) {

        final PropertyDescriptor idProperty
            = properties.stream().filter(property -> ID_FIELD.equals(property.fieldName())).findFirst().orElse(null);

        if (idProperty == null) {

            return;
        }

        builder.addMethod(MethodSpec.methodBuilder("compareTo")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.INT)
            .addParameter(ParameterizedTypeName.get(DtoClassNames.IDENTIFIABLE, idProperty.type()), "other")
            .addStatement("return $T.compare($N, other.getId(), $T.nullsFirst($T.naturalOrder()))", Objects.class,
                ID_FIELD, Comparator.class, Comparator.class)
            .build());
    }
}
