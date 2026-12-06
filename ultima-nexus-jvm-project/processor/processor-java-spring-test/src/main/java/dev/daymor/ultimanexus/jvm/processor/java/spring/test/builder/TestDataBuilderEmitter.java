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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.builder;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationBounds;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SeedVariation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;

/**
 * Emits a {@code {Entity}TestDataBuilder} static utility supplying
 * sensible defaults for an entity's non-relationship scalar
 * properties.
 *
 * <p>
 * Shape:
 * </p>
 *
 * <pre>{@code
 * public final class CompanyTestDataBuilder {
 *
 *     public static CompanyEntity aCompany() {
 *         return CompanyEntity.builder()
 *             .name("Sample Name")
 *             ...
 *             .build();
 *     }
 * }
 * }</pre>
 *
 * <p>
 * The factory returns the built entity directly so the test-data
 * builder compiles cleanly even when the entity class is itself
 * generated in the same annotation-processing round — referencing
 * the Lombok-generated nested {@code Builder} type as a return
 * value can fail to resolve under cross-processor visibility
 * limits.
 * </p>
 *
 * <p>
 * Strings get {@code "Sample <FieldName>"}. Integers, longs and
 * doubles get a small positive sentinel. Booleans default to
 * {@code true}. Enums get their first declared constant
 * ({@code <Enum>.values()[0]}), except a state machine's state field,
 * which gets the machine's initial state. A non-key UUID gets a fixed
 * sample; the identifier itself is not pre-stamped (the persistence layer
 * generates it). Each embedded value is built through its
 * all-args constructor from the same member defaults, since leaving it
 * unset writes {@code NULL} into every column it owns. Relationships and
 * unsupported types are skipped — the user can call the entity's own
 * {@code toBuilder()} on the returned instance to override fields.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TestClassWithoutTestCases")
public final class TestDataBuilderEmitter {

    /** The row-index parameter the distinct factory takes. */
    private static final String INDEX_PARAM = "index";

    /** The Javadoc return line every factory shares. */
    private static final String RETURNS_ENTITY_DOC = "@return the pre-populated entity\n";

    /** The class-name suffix. */
    private static final String CLASS_SUFFIX = "TestDataBuilder";

    /** The factory-method prefix. */
    private static final String METHOD_PREFIX = "a";

    /** FQN of the {@code @ValueObject} annotation — fields carrying it are folded into a nested embeddable. */
    private static final String VALUE_OBJECT_FQN = "dev.daymor.ultimanexus.jvm.annotation.ValueObject";

    /**
     * Sample numeric default — deliberately larger than a sample
     * string's length so cross-field invariants of the common
     * "{@code numeric >= text.length()}" shape hold.
     */
    private static final int SAMPLE_NUMBER = 100;

    /** The {@code java.math} package. */
    private static final String JAVA_MATH = "java.math";

    /** {@code java.math.BigDecimal} type. */
    private static final ClassName BIG_DECIMAL = ClassName.get(JAVA_MATH, "BigDecimal");

    /** {@code java.math.BigInteger} type. */
    private static final ClassName BIG_INTEGER = ClassName.get(JAVA_MATH, "BigInteger");

    /** JavaPoet template for a {@code BigDecimal}/{@code BigInteger} {@code valueOf(long)} literal. */
    private static final String BIG_VALUE_OF = "$T.valueOf($LL)";

    /** The closing {@code build()} call of a generated factory's builder chain, on its own line. */
    private static final String BUILD_CALL = "\n        .build()";

    /** One chained builder setter call, on its own line of the generated factory. */
    private static final String BUILDER_SETTER = "\n        .$N($L)";

    private TestDataBuilderEmitter() {

        // Not instantiable
    }

    /**
     * Emits the test-data builder.
     *
     * @param  metadata      the entity metadata
     * @param  processorName the {@code @Generated.value}
     * @param  compositeKey  the composite-key shape when the entity has an
     *                       {@code @EmbeddedId}, or {@code null} for a
     *                       single-column id
     * @param  embeddables   the embedded values the generated entity holds
     * @return               the file, never {@code null}
     */
    public static JavaFile emit(
        final EntityMetadata metadata, final String processorName, @Nullable final CompositeKeyTestInfo compositeKey,
        final List<EmbeddableTypeInfo> embeddables) {

        final String className = metadata.entitySimpleName() + CLASS_SUFFIX;
        final ClassName entityType = metadata.entityTypeName();
        final String factoryName = METHOD_PREFIX + metadata.entitySimpleName();

        final MethodSpec.Builder factory = MethodSpec.methodBuilder(factoryName)
            .addJavadoc("Creates a new {@code $L} pre-populated with sensible scalar defaults.\n",
                metadata.entitySimpleName())
            .addJavadoc(RETURNS_ENTITY_DOC)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(entityType)
            .addCode("return $T.builder()", entityType);

        if (compositeKey != null) {

            factory.addCode("\n        .id($L)", CompositeKeyTestSupport.newIdExpression(compositeKey));
        }

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isValueObjectGrouped(property)) {

                continue;
            }
            final CodeBlock defaultExpr = defaultForProperty(property, ownership, metadata.stateMachine());

            if (defaultExpr != null) {

                factory.addCode(BUILDER_SETTER, property.fieldName(), defaultExpr);
            }
        }

        for (final EmbeddableTypeInfo embeddable: embeddables) {

            factory.addCode(BUILDER_SETTER, embeddable.embeddedFieldName(), embeddedInstance(embeddable));
        }
        factory.addStatement(BUILD_CALL);

        final TypeSpec.Builder type = TypeSpec.classBuilder(className)
            .addJavadoc("Test-data builder for {@link $T}.\n", entityType)
            .addJavadoc("\n<p>Returns a Lombok builder pre-populated with deterministic scalar defaults.\n")
            .addJavadoc("Override individual fields via the fluent API before calling {@code .build()}.</p>\n")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addMethod(
                MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).addCode("// Not instantiable\n").build())
            .addMethod(factory.build())
            .addMethod(distinctFactory(metadata, entityType, factoryName));
        StoredSeeds.addTo(type, metadata, factoryName);

        return JavaFile.builder(entityType.packageName(), type.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * The index-varying factory: row {@code index} of a seed.
     *
     * <p>
     * Seeding several rows means calling the factory several times, and a
     * constant value for a unique field makes every call after the first
     * violate the constraint — reported against whichever assertion read the
     * short collection rather than against the fixture. The overload gives every
     * field a unique rule needs varied a value distinct per index and leaves
     * every other default alone, so a caller that needs distinct rows asks for
     * them explicitly.
     * </p>
     *
     * @param  metadata    the entity metadata.
     * @param  entityType  the generated entity type.
     * @param  factoryName the constant factory's name, reused for the overload.
     * @return             the overload.
     */
    private static MethodSpec distinctFactory(
        final EntityMetadata metadata, final ClassName entityType, final String factoryName) {

        final List<SeedVariation> variations = UniqueSeedFields.of(metadata);
        final MethodSpec.Builder factory = MethodSpec.methodBuilder(factoryName)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM, Modifier.FINAL).build());

        if (variations.isEmpty()) {

            // Emitted regardless so a caller seeding N rows can always ask for row `index` without
            // knowing whether this particular entity constrains anything. With nothing to vary it is
            // the constant row, which is correct: there is no constraint for a repeat to violate.
            return factory
                .addJavadoc("Creates a new {@code $L}; the index is accepted for a uniform seeding\n",
                    metadata.entitySimpleName())
                .addJavadoc("call site, and ignored because no field of this entity is unique.\n")
                .addJavadoc("@param  $N the caller's row index, ignored\n", INDEX_PARAM)
                .addJavadoc(RETURNS_ENTITY_DOC)
                .addStatement("return $N()", factoryName)
                .build();
        }
        final CodeBlock index = CodeBlock.of("$N", INDEX_PARAM);
        factory
            .addJavadoc("Creates a new {@code $L} whose unique fields are distinct per index.\n",
                metadata.entitySimpleName())
            .addJavadoc("@param  $N the caller's row index\n", INDEX_PARAM)
            .addJavadoc(RETURNS_ENTITY_DOC)
            .addCode("return $N().toBuilder()", factoryName);

        for (final SeedVariation variation: variations) {

            factory.addCode(BUILDER_SETTER, variation.fieldName(), variation.value(index));
        }
        return factory.addStatement(BUILD_CALL).build();
    }

    private static boolean isValueObjectGrouped(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotation.type instanceof final ClassName className && VALUE_OBJECT_FQN.equals(className.toString())) {

                return true;
            }
        }
        return false;
    }

    // A row seeded straight through the repository skips the request path entirely, so the owner
    // column carries whatever this builder writes -- and a sampled value belongs to nobody the suite
    // can authenticate as. The suite then reads its own seeded rows back as an empty page, which is
    // what a correct narrowing returns and so reads as a framework defect rather than a seeding one.
    //
    // But ONLY for that path. A suite seeding over HTTP posts this body to the server, which stamps the
    // owner from the caller's own scope -- and a body naming a subject the caller is not is refused, as
    // it should be. A stamped owner here would therefore break every cross-entity link seed, because the
    // host suite authenticates as itself while the target's builder had named a different subject.
    //
    // A state machine's state column is seeded with the machine's initial state -- the state every
    // row created over HTTP starts in -- so a seeded row answers the same transitions a created one does.
    private static @Nullable CodeBlock defaultForProperty(
        final PropertyDescriptor property, final OwnershipTestPlan ownership,
        final StateMachineDescriptor stateMachine) {

        if (ownership.ownsField(property.fieldName())) {

            return ownership.seededOwner();
        }

        if (stateMachine.isStateField(property.fieldName()) && !stateMachine.initialState().isEmpty()) {

            return CodeBlock.of("$T.$N", stateMachine.stateType().withoutAnnotations(), stateMachine.initialState());
        }
        return sampleOf(property);
    }

    private static @Nullable CodeBlock sampleOf(final PropertyDescriptor property) {

        if (property.isEnum()) {

            return CodeBlock.of("$T.values()[0]", property.type());
        }
        return defaultForType(property.fieldName(), property.type(),
            ValidationBounds.sampleWithin(property, SAMPLE_NUMBER));
    }

    // Built through the all-args constructor both a generated wrapper and a user record expose, with the
    // members in the order the embeddable declares them.
    private static CodeBlock embeddedInstance(final EmbeddableTypeInfo embeddable) {

        final List<CodeBlock> arguments
            = embeddable.properties().stream().map(TestDataBuilderEmitter::memberSample).toList();
        return CodeBlock.of("new $T($L)", embeddable.generatedClassName(), CodeBlock.join(arguments, ", "));
    }

    // A member with no sample stays empty: null for a reference, zero for a primitive, which has no null.
    private static CodeBlock memberSample(final PropertyDescriptor member) {

        final CodeBlock sample = sampleOf(member);

        if (sample != null) {

            return sample;
        }

        if (member.type().isPrimitive()) {

            return CodeBlock.of("($T) 0", member.type());
        }
        return CodeBlock.of("null");
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private static @Nullable
        CodeBlock defaultForType(final String fieldName, final TypeName declared, final long sample) {

        final CodeBlock result;

        if (matches(declared, TypeName.INT)) {

            result = CodeBlock.of("$L", sample);
        } else if (matches(declared, TypeName.LONG)) {

            result = CodeBlock.of("$LL", sample);
        } else if (matches(declared, TypeName.SHORT)) {

            result = CodeBlock.of("(short) $L", sample);
        } else if (matches(declared, TypeName.DOUBLE)) {

            result = CodeBlock.of("$L.0", sample);
        } else if (matches(declared, TypeName.FLOAT)) {

            result = CodeBlock.of("$L.0f", sample);
        } else if (BIG_DECIMAL.equals(declared)) {

            result = CodeBlock.of(BIG_VALUE_OF, BIG_DECIMAL, sample);
        } else if (BIG_INTEGER.equals(declared)) {

            result = CodeBlock.of(BIG_VALUE_OF, BIG_INTEGER, sample);
        } else if (matches(declared, TypeName.BOOLEAN)) {

            result = CodeBlock.of("true");
        } else if (ClassName.get(String.class).equals(declared)) {

            result = CodeBlock.of("$S", SampleValues.forStringField(fieldName));
        } else {

            result = temporalDefault(declared);
        }
        return result;
    }

    // A component with no sample is left unset by the builder, which for a non-null column means the
    // INSERT omits it and the database rejects the row -- so every type the persistence backends map
    // needs one. The text comes from the same table the request-body generator reads, so a generated
    // entity and a generated request agree on the value by construction.
    private static @Nullable CodeBlock temporalDefault(final TypeName declared) {

        final String text = SampleValues.forTemporalType(declared);
        final String uuid = SampleValues.forUuidType(declared);

        if (text != null) {

            return CodeBlock.of("$T.parse($S)", declared, text);
        }

        if (uuid != null) {

            return CodeBlock.of("$T.fromString($S)", declared, uuid);
        }
        return null;
    }

    private static boolean matches(final TypeName declared, final TypeName primitive) {

        return primitive.equals(declared) || primitive.box().equals(declared);
    }
}
