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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}ReactiveSubjectDataContribution} — the
 * reactive peer answering an access export and an erasure for one entity
 * holding personal data.
 *
 * <p>
 * It exists alongside the blocking generator rather than replacing it
 * because the two run on different persistence stacks: the blocking
 * contribution issues JPQL through an {@code EntityManager}, this one
 * issues criteria through an {@code R2dbcEntityTemplate}. Wrapping either
 * to serve the other would mean blocking the event loop or opening a
 * transaction the reactive stack cannot join.
 * </p>
 *
 * <p>
 * The erasure semantics match the blocking form exactly, so a subject is
 * shredded identically whichever stack the application runs on: anonymizing
 * writes each field's declared replacement, a hard delete removes the rows,
 * and a crypto-shred defers to the orchestrator destroying the key.
 * </p>
 *
 * {@snippet :
 *
 * ReactivePrivacyContributionGenerator gen
 *     = new ReactivePrivacyContributionGenerator("com.example", "Order", config, "customer_id", 1, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    PrivacyStackClassNames
 * @since  0.9.0
 */
public final class ReactivePrivacyContributionGenerator {

    /** Suffix forming the generated reactive contribution class name. */
    private static final String SUFFIX = "ReactiveSubjectDataContribution";

    /** The entity-template field name on the generated contribution. */
    private static final String TEMPLATE_FIELD = "template";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** The SPI method naming the entity a contribution answers for. */
    private static final String ENTITY_TYPE_METHOD = "entityType";

    /** The generated method parameter naming the subject. */
    private static final String SUBJECT_ARGUMENT = "subject";

    /** The generated method parameter naming the erasure strategy. */
    private static final String STRATEGY_ARGUMENT = "strategy";

    /** JavaPoet format returning a zero row count. */
    private static final String RETURN_NO_ROWS = "return $T.just(0L)";

    /** The package the generated contribution is emitted into. */
    private final String packageName;

    /** The simple name of the entity this contribution answers for. */
    private final String entitySimpleName;

    /** The persistent entity type the generated statements read and write. */
    private final ClassName entityType;

    /** The entity's resolved personal-data configuration. */
    private final PersonalDataConfig config;

    /** How this entity reaches the data subject. */
    private final PrivacySubjectPath subjectPath;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a reactive contribution generator for one personal-data
     * entity.
     *
     * @param packageName      the package to emit into.
     * @param entitySimpleName the entity's simple name.
     * @param entityType       the persistent entity type the statements
     *                         read and write.
     * @param config           the entity's personal-data configuration.
     * @param subjectPath      how this entity reaches the data subject.
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}.
     */
    public ReactivePrivacyContributionGenerator(
        final String packageName, final String entitySimpleName, final ClassName entityType,
        final PersonalDataConfig config, final PrivacySubjectPath subjectPath, final String processorName) {

        this.packageName = Objects.requireNonNull(packageName, "packageName");
        this.entitySimpleName = Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        this.entityType = Objects.requireNonNull(entityType, "the persistent entity type");
        this.config = Objects.requireNonNull(config, "config");
        this.subjectPath = Objects.requireNonNull(subjectPath, "subjectPath");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the reactive subject-data contribution as a
     * {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder type = TypeSpec.classBuilder(entitySimpleName + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addSuperinterface(PrivacyStackClassNames.REACTIVE_SUBJECT_CONTRIB)
            .addField(FieldSpec
                .builder(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, TEMPLATE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addMethod(constructor())
            .addMethod(entityTypeMethod())
            .addMethod(erasureOrderMethod())
            .addMethod(read())
            .addMethod(erase());

        if (!config.fields().isEmpty()) {

            type.addMethod(toRecord());
        }
        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(R2dbcClassNames.R2DBC_ENTITY_TEMPLATE, TEMPLATE_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", TEMPLATE_FIELD, TEMPLATE_FIELD)
            .build();
    }

    private MethodSpec entityTypeMethod() {

        return MethodSpec.methodBuilder(ENTITY_TYPE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(String.class))
            .addStatement("return $S", entitySimpleName)
            .build();
    }

    private MethodSpec erasureOrderMethod() {

        return MethodSpec.methodBuilder("erasureOrder")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.INT)
            .addStatement("return $L", subjectPath.erasureOrder())
            .build();
    }

    private MethodSpec read() {

        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(ReactorClassNames.FLUX, PrivacyStackClassNames.SUBJECT_RECORD);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("read")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(ParameterSpec.builder(PrivacyStackClassNames.SUBJECT_REF, SUBJECT_ARGUMENT)
                .addModifiers(Modifier.FINAL)
                .build());

        if (config.fields().isEmpty()) {

            method.addComment("The entity holds no personal field of its own; it exists in the graph only as a path "
                + "to the subject.");
            method.addStatement("return $T.empty()", ReactorClassNames.FLUX);
            return method.build();
        }
        method.addStatement("return $N.select($T.class).matching($L).all().map(this::toRecord)", TEMPLATE_FIELD,
            entityType, subjectCriteria());
        return method.build();
    }

    private MethodSpec erase() {

        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Long.class));
        final MethodSpec.Builder method = MethodSpec.methodBuilder("erase")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(ParameterSpec.builder(PrivacyStackClassNames.SUBJECT_REF, SUBJECT_ARGUMENT)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(PrivacyStackClassNames.ERASURE_STRATEGY, STRATEGY_ARGUMENT)
                .addModifiers(Modifier.FINAL)
                .build());

        method.beginControlFlow("if ($N == $T.CRYPTO_SHRED)", STRATEGY_ARGUMENT,
            PrivacyStackClassNames.ERASURE_STRATEGY);
        method.addComment("The rows stay; destroying the subject's key is what makes their encrypted values "
            + "unreadable, and the orchestrator does that once for the whole graph.");
        method.addStatement(RETURN_NO_ROWS, ReactorClassNames.MONO);
        method.endControlFlow();

        method.beginControlFlow("if ($N == $T.HARD_DELETE)", STRATEGY_ARGUMENT,
            PrivacyStackClassNames.ERASURE_STRATEGY);
        method.addStatement("return $N.delete($T.class).matching($L).all()", TEMPLATE_FIELD, entityType,
            subjectCriteria());
        method.endControlFlow();

        if (config.fields().isEmpty()) {

            method.addComment(
                "Nothing to anonymize: the entity carries no personal field, only the path reaching " + "the subject.");
            method.addStatement(RETURN_NO_ROWS, ReactorClassNames.MONO);
            return method.build();
        }
        method.addStatement("return $N.update($T.class).matching($L).apply($L)", TEMPLATE_FIELD, entityType,
            subjectCriteria(), anonymizeUpdate());
        return method.build();
    }

    private MethodSpec toRecord() {

        final ParameterizedTypeName valueMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            ClassName.get(String.class), ClassName.get(Object.class));
        final MethodSpec.Builder method = MethodSpec.methodBuilder("toRecord")
            .addModifiers(Modifier.PRIVATE)
            .returns(PrivacyStackClassNames.SUBJECT_RECORD)
            .addParameter(ParameterSpec.builder(entityType, "row").addModifiers(Modifier.FINAL).build())
            .addStatement("final $T values = new $T<>()", valueMap, ClassName.get(LinkedHashMap.class));

        for (final PersonalFieldConfig field: config.fields()) {

            method.addStatement("values.put($S, row.get$L())", field.name(),
                NamingConventions.capitalize(field.name()));
        }
        method.addStatement("return $T.of($S, $T.valueOf(row.getId()), values)", PrivacyStackClassNames.SUBJECT_RECORD,
            entitySimpleName, ClassName.get(String.class));
        return method.build();
    }

    private CodeBlock subjectCriteria() {

        return CodeBlock.of("$T.query($T.where($S).is($L))", R2dbcClassNames.QUERY, R2dbcClassNames.CRITERIA,
            subjectPath.expression(), boundSubjectId());
    }

    /**
     * Returns the expression the subject's identifier is matched by.
     *
     * <p>
     * A privacy request names the subject as text, because it arrives over
     * HTTP; the column it matches is whatever type the entity's identifier
     * is. Matching the raw text would fail at execution rather than at
     * compile time, so the conversion is emitted here.
     * </p>
     *
     * @return the matched identifier expression.
     */
    private CodeBlock boundSubjectId() {

        return FrontendCoercion.coerce(CodeBlock.of("$N.subjectId()", SUBJECT_ARGUMENT), subjectPath.idType());
    }

    private CodeBlock anonymizeUpdate() {

        final Map<String, CodeBlock> assignments = new LinkedHashMap<>();

        for (final PersonalFieldConfig field: config.fields()) {

            assignments.put(field.name(), anonymizedLiteral(field));
        }
        final CodeBlock.Builder update = CodeBlock.builder();
        boolean first = true;

        for (final Map.Entry<String, CodeBlock> entry: assignments.entrySet()) {

            if (first) {

                update.add("$T.update($S, $L)", R2dbcClassNames.UPDATE, entry.getKey(), entry.getValue());
                first = false;
            } else {

                update.add(".set($S, $L)", entry.getKey(), entry.getValue());
            }
        }
        return update.build();
    }

    private static CodeBlock anonymizedLiteral(final PersonalFieldConfig field) {

        if (field.clearsToNull()) {

            return CodeBlock.of("null");
        }
        return CodeBlock.of("$S", field.anonymizedAs());
    }
}
