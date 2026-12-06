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
import java.util.List;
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
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}SubjectDataContribution} — the bean
 * answering an access export and an erasure for one entity holding
 * personal data.
 *
 * <p>
 * Each contribution knows one thing the orchestrator does not: the JPQL
 * path from this entity back to the data subject. The subject entity
 * matches on its own identifier; every other entity matches through the
 * field the reference scan resolved. Emitting the path as a literal is
 * what lets the runtime answer a privacy request with no reflection over
 * the entity model.
 * </p>
 *
 * <p>
 * An anonymizing erasure issues a bulk update writing each personal field's
 * declared replacement, a hard delete removes the rows outright, and a
 * crypto-shred leaves the rows alone — its erasure is the destruction of the
 * subject's key, which the orchestrator performs once for the whole graph
 * rather than per entity.
 * </p>
 *
 * {@snippet :
 *
 * PrivacyContributionGenerator gen
 *     = new PrivacyContributionGenerator("com.example", "Order", config, "customer.id", 1, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    PrivacyStackClassNames
 * @since  0.9.0
 */
public final class PrivacyContributionGenerator {

    /** Suffix forming the generated contribution class name. */
    private static final String SUFFIX = "SubjectDataContribution";

    /** The entity-manager field name on the generated contribution. */
    private static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** The SPI method naming the entity a contribution answers for. */
    private static final String ENTITY_TYPE_METHOD = "entityType";

    /** The generated method parameter naming the subject. */
    private static final String SUBJECT_ARGUMENT = "subject";

    /** The generated method parameter naming the erasure strategy. */
    private static final String STRATEGY_ARGUMENT = "strategy";

    /** JavaPoet format returning a zero row count. */
    private static final String RETURN_NO_ROWS = "return 0L";

    /** JavaPoet format issuing a bulk statement bound to the subject. */
    private static final String EXECUTE_UPDATE = "return $N.createQuery($S).setParameter($S, $L).executeUpdate()";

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

    /** The JPQL statements this contribution issues. */
    private final PrivacySubjectQueries queries;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a contribution generator for one personal-data entity.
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
    public PrivacyContributionGenerator(
        final String packageName, final String entitySimpleName, final ClassName entityType,
        final PersonalDataConfig config, final PrivacySubjectPath subjectPath, final String processorName) {

        this.packageName = Objects.requireNonNull(packageName, "packageName");
        this.entitySimpleName = Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        this.entityType = Objects.requireNonNull(entityType, "the persistent entity type");
        this.config = Objects.requireNonNull(config, "config");
        this.subjectPath = Objects.requireNonNull(subjectPath, "subjectPath");
        this.queries = new PrivacySubjectQueries(entityType.simpleName(), config, subjectPath);
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the subject-data contribution as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder type = TypeSpec.classBuilder(entitySimpleName + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addSuperinterface(PrivacyStackClassNames.SUBJECT_CONTRIB)
            .addField(FieldSpec
                .builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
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
            .addParameter(ParameterSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", ENTITY_MANAGER_FIELD, ENTITY_MANAGER_FIELD)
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
            = ParameterizedTypeName.get(ClassName.get(List.class), PrivacyStackClassNames.SUBJECT_RECORD);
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
            method.addStatement("return $T.of()", ClassName.get(List.class));
            return method.build();
        }
        method.addStatement("final $T<$T> rows = $N.createQuery($S, $T.class).setParameter($S, $L).getResultList()",
            ClassName.get(List.class), entityType, ENTITY_MANAGER_FIELD, queries.select(), entityType,
            PrivacySubjectQueries.SUBJECT_PARAMETER, boundSubjectId());
        method.addStatement("return rows.stream().map(this::toRecord).toList()");
        return method.build();
    }

    private MethodSpec erase() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("erase")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.LONG)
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
        method.addStatement(RETURN_NO_ROWS);
        method.endControlFlow();

        method.beginControlFlow("if ($N == $T.HARD_DELETE)", STRATEGY_ARGUMENT,
            PrivacyStackClassNames.ERASURE_STRATEGY);
        method.addStatement(EXECUTE_UPDATE, ENTITY_MANAGER_FIELD, queries.delete(),
            PrivacySubjectQueries.SUBJECT_PARAMETER, boundSubjectId());
        method.endControlFlow();

        if (config.fields().isEmpty()) {

            method.addComment(
                "Nothing to anonymize: the entity carries no personal field, only the path reaching " + "the subject.");
            method.addStatement(RETURN_NO_ROWS);
            return method.build();
        }
        method.addStatement(EXECUTE_UPDATE, ENTITY_MANAGER_FIELD, queries.anonymize(),
            PrivacySubjectQueries.SUBJECT_PARAMETER, boundSubjectId());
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

    /**
     * Returns the expression binding the subject's identifier to the JPQL
     * parameter.
     *
     * <p>
     * A privacy request names the subject as text, because it arrives over
     * HTTP; the column it matches is whatever type the entity's identifier
     * is. Binding the raw text would fail at execution rather than at
     * compile time, so the conversion is emitted here.
     * </p>
     *
     * @return the bound identifier expression.
     */
    private CodeBlock boundSubjectId() {

        return FrontendCoercion.coerce(CodeBlock.of("$N.subjectId()", SUBJECT_ARGUMENT), subjectPath.idType());
    }
}
