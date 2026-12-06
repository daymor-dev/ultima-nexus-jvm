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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.PortInterfaceEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ai.PromptTemplateRenderer;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ai.SpringAiClassNames;

/**
 * Generates the {@code {Entity}OutputPort} {@code @Component} for a
 * store-free {@code @CallAi} entity — a driven output adapter that fulfils
 * the entity's write ports by calling an AI model instead of persisting, so a
 * core can run with no database.
 *
 * <p>
 * Emitted when the entity's adapter plan carries the AI output adapter and no
 * relational store (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasStoreFreeAi()}).
 * On {@code save} the {@code @CallAi} prompt template is rendered from the
 * model's fields, the model is called through the vendor-neutral
 * {@code AiCompletionPort} (or {@code AiStructuredPort} for a typed result),
 * and the result is written into the {@code into} field. Identity is assigned
 * in the adapter on save, matching the store-free distributed-systems
 * practice; the surface is therefore restricted to UUID-keyed entities
 * (enforced by {@link AiOutputPrecondition}).
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new AiOutputAdapterGenerator(metadata, "proc.Name", directive).generate();
 *
 * // Produces (COMPLETION, into = "result"):
 * // @Component
 * // public class SummaryOutputPort implements OutputPortSave<Summary> {
 * //     public Summary save(Summary model) {
 * //         Summary withId = model.getId() == null
 * //             ? model.toBuilder().id(UUID.randomUUID()).build() : model;
 * //         String aiResult = aiCompletionPort.complete(AiPrompt.of("summarizer", "Summarize: " + withId.getBody()));
 * //         return withId.toBuilder().result(aiResult).build();
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @since  0.9.0
 */
public final class AiOutputAdapterGenerator {

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The id-stamped local variable name. */
    private static final String WITH_ID = "withId";

    /** The AI-result local variable name. */
    private static final String RESULT_VAR = "aiResult";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata supplying names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The neutral {@code @CallAi} reading. */
    private final AiDirective directive;

    /**
     * Creates a generator for the entity's store-free AI output adapter.
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     * @param aiDirective    the neutral {@code @CallAi} reading.
     */
    public AiOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final AiDirective aiDirective) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.directive = aiDirective;
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and its
     * backing {@code {Entity}PersistenceAdapter} store-free AI {@code @Component}
     * as a pair of {@link JavaFile}s, in that order.
     *
     * @return the generated port interface and adapter, in that order.
     */
    public List<JavaFile> generate() {

        final CrudOperationSet ops = metadata.operations();
        final ClassName modelType = DomainTypes.domainOf(metadata);
        final TypeName idType = metadata.boxedIdType();
        final boolean structured = directive.capability() == AiCapability.STRUCTURED;

        final List<TypeName> superInterfaces = portSuperInterfaces(ops, modelType, idType);

        final JavaFile portInterface = PortInterfaceEmitter.emit(metadata.packageName(),
            DomainTypes.writeOutputPortSimpleName(metadata), superInterfaces, processorName);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(DomainTypes.persistenceAdapterSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(generatedAnnotation())
            .addSuperinterface(ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata)))
            .addField(portField(structured))
            .addMethod(constructor(structured));

        addMethods(builder, ops, modelType, idType, structured);

        final JavaFile adapter = JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
        return List.of(portInterface, adapter);
    }

    private List<TypeName> portSuperInterfaces(
        final CrudOperationSet ops, final ClassName modelType, final TypeName idType) {

        final List<TypeName> superInterfaces = new ArrayList<>();

        if (ops.hasSave()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, modelType));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasDeleteById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_EXISTS_BY_ID, idType));
        }

        if (ops.hasUpdateById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_UPDATE_BY_ID, idType, modelType));
        }

        if (ops.hasDeleteById()) {

            superInterfaces.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_DELETE_BY_ID, idType));
        }
        return superInterfaces;
    }

    private void addMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName modelType, final TypeName idType,
        final boolean structured) {

        if (ops.hasSave()) {

            builder.addMethod(saveMethod(modelType, structured));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasDeleteById()) {

            builder.addMethod(existsByIdMethod(idType));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(updateByIdMethod(modelType, idType, structured));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(deleteByIdMethod(idType));
        }
    }

    private MethodSpec saveMethod(final ClassName modelType, final boolean structured) {

        return MethodSpec.methodBuilder("save")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(modelType)
            .addParameter(ParameterSpec.builder(modelType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T $L = $N.getId() == null ? $N.toBuilder().id($T.randomUUID()).build() : $N",
                modelType, WITH_ID, MODEL_PARAM, MODEL_PARAM, ClassName.get(UUID.class), MODEL_PARAM)
            .addCode(enrichmentCode(WITH_ID, structured))
            .build();
    }

    private MethodSpec updateByIdMethod(final ClassName modelType, final TypeName idType, final boolean structured) {

        return MethodSpec.methodBuilder("updateById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(modelType)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(modelType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T $L = $N.toBuilder().id(id).build()", modelType, WITH_ID, MODEL_PARAM)
            .addCode(enrichmentCode(WITH_ID, structured))
            .build();
    }

    private CodeBlock enrichmentCode(final String source, final boolean structured) {

        final CodeBlock prompt = CodeBlock.of("$T.of($S, $L)", SpringAiClassNames.AI_PROMPT, directive.model(),
            PromptTemplateRenderer.render(directive.prompt(), source));
        final CodeBlock.Builder body = CodeBlock.builder();

        if (structured) {

            final TypeName intoType = intoFieldType();
            body.addStatement("final $T $L = $N.complete($L, $T.class)", intoType, RESULT_VAR, portFieldName(true),
                prompt, intoType);
        } else {

            body.addStatement("final $T $L = $N.complete($L)", ClassName.get(String.class), RESULT_VAR,
                portFieldName(false), prompt);
        }
        body.addStatement("return $L.toBuilder().$L($L).build()", source, directive.into(), RESULT_VAR);
        return body.build();
    }

    private TypeName intoFieldType() {

        return metadata.properties()
            .stream()
            .filter(property -> property.fieldName().equals(directive.into()))
            .map(PropertyDescriptor::type)
            .findFirst()
            .orElse(ClassName.get(String.class));
    }

    private static MethodSpec existsByIdMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("existsById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return true")
            .build();
    }

    private static MethodSpec deleteByIdMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addComment("no store to delete from")
            .build();
    }

    private FieldSpec portField(final boolean structured) {

        return FieldSpec.builder(portType(structured), portFieldName(structured), Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    private MethodSpec constructor(final boolean structured) {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(portType(structured), portFieldName(structured))
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", portFieldName(structured), portFieldName(structured))
            .build();
    }

    private static ClassName portType(final boolean structured) {

        if (structured) {

            return SpringAiClassNames.AI_STRUCTURED_PORT;
        }
        return SpringAiClassNames.AI_COMPLETION_PORT;
    }

    private static String portFieldName(final boolean structured) {

        if (structured) {

            return "aiStructuredPort";
        }
        return "aiCompletionPort";
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
