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

import java.util.Map;
import java.util.Objects;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Generates the {@code {Entity}AuditedEntityContribution} — the bean
 * registering its entity as audited, and naming the recording strategy
 * the entity declared.
 *
 * <p>
 * The runtime registry merges every such bean at startup, so adding
 * {@code @History} to an entity is enough to start recording its
 * revisions: no central list to edit, no property to set. When the entity
 * restricts a field, the contribution also names the response type
 * carrying those restrictions, so the trail masks a field exactly as the
 * entity's own reads do.
 * </p>
 *
 * {@snippet :
 *
 * AuditedEntityContributionGenerator gen
 *     = new AuditedEntityContributionGenerator(metadata, HistoryStrategy.SNAPSHOT, responseType, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryStackClassNames
 * @since  0.9.0
 */
public final class AuditedEntityContributionGenerator {

    /** Suffix forming the generated contribution class name. */
    private static final String SUFFIX = "AuditedEntityContribution";

    /** The Spring stereotype marking the generated contribution a bean. */
    private static final ClassName COMPONENT = ClassName.get("org.springframework.stereotype", "Component");

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The recording strategy the entity declared. */
    private final HistoryStrategy strategy;

    /** The type carrying the entity's field restrictions, or {@code null} when it restricts none. */
    @Nullable
    private final ClassName restrictedType;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a contribution generator for the given audited entity.
     *
     * @param metadata       the entity metadata.
     * @param strategy       the recording strategy the entity declared.
     * @param restrictedType the type carrying the entity's field
     *                       restrictions, or {@code null} when it
     *                       restricts none.
     * @param processorName  the canonical processor name for
     *                       {@code @Generated}.
     */
    public AuditedEntityContributionGenerator(
        final EntityMetadata metadata, final HistoryStrategy strategy, final @Nullable ClassName restrictedType,
        final String processorName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.strategy = Objects.requireNonNull(strategy, "strategy");
        this.restrictedType = restrictedType;
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the audited-entity contribution as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder type = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(COMPONENT)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addSuperinterface(HistoryStackClassNames.AUDITED_ENTITY_CONTRIBUTION)
            .addMethod(contribute());

        if (restrictedType != null) {

            type.addMethod(restrictedTypes(restrictedType));
        }
        return JavaFile.builder(metadata.packageName(), type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec contribute() {

        final ParameterizedTypeName returnType = ParameterizedTypeName.get(ClassName.get(Map.class),
            ClassName.get(String.class), HistoryStackClassNames.HISTORY_STRATEGY);
        return MethodSpec.methodBuilder("contribute")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement("return $T.of($S, $T.$L)", ClassName.get(Map.class), metadata.entitySimpleName(),
                HistoryStackClassNames.HISTORY_STRATEGY, strategy.name())
            .build();
    }

    private MethodSpec restrictedTypes(final ClassName carrier) {

        final ParameterizedTypeName classOfAny
            = ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class));
        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class), classOfAny);
        return MethodSpec.methodBuilder("restrictedTypes")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(CodeBlock.of("return $T.of($S, $T.class)", ClassName.get(Map.class),
                metadata.entitySimpleName(), carrier))
            .build();
    }
}
