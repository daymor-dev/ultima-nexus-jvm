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
import java.util.concurrent.Flow;

import javax.annotation.processing.Generated;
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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.PortInterfaceEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the reactive {@code {Entity}OutputPort} {@code @Component} — a
 * driven output adapter that fulfils the entity's reactive write output
 * ports by publishing events non-blockingly instead of persisting, so a
 * reactive core can run with no database.
 *
 * <p>
 * The reactive peer of {@link MessagingOutputAdapterGenerator}: emitted
 * when the entity's adapter plan carries the reactive messaging output
 * adapter (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasReactiveMessagingOutput()}).
 * Each write is turned into a domain event published through the
 * {@code ReactiveEventPublisherPort} — the reactive publication seam — and
 * every method returns a {@link java.util.concurrent.Flow.Publisher}: the
 * publisher's completion is bridged to Reactor with
 * {@code ReactorFlow.toFlux}, chained before emitting the
 * id-stamped model, and bridged back with {@code publisherToFlowPublisher},
 * so Reactor never reaches the application's reactive ports. Identity is
 * assigned in the adapter on save, matching the distributed-systems
 * practice of application-generated identifiers; the surface is therefore
 * restricted to UUID-keyed entities (enforced by
 * {@link MessagingOutputPrecondition}).
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveMessagingOutputAdapterGenerator(metadata, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @since  0.9.0
 */
public final class ReactiveMessagingOutputAdapterGenerator {

    /** Sub-package the generated event records are emitted into. */
    private static final String EVENT_SUBPACKAGE = "event";

    /** Suffix of the generated created-event record. */
    private static final String CREATED_EVENT_SUFFIX = "CreatedEvent";

    /** Suffix of the generated updated-event record. */
    private static final String UPDATED_EVENT_SUFFIX = "UpdatedEvent";

    /** Suffix of the generated deleted-event record. */
    private static final String DELETED_EVENT_SUFFIX = "DeletedEvent";

    /** The injected reactive event-publisher field name. */
    private static final String PUBLISHER_FIELD = "eventPublisher";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Statement template publishing the freshly-built event and emitting the id-stamped model. */
    private static final String PUBLISH_THEN_RETURN
        = "return $T.toFlow($T.toFlux($N" + ".publish(new $T(withId))).then($T.just(withId)))";

    /** Entity metadata supplying names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for the entity's reactive messaging output
     * adapter.
     *
     * <p>
     * The two store-free constraints — an application-assigned UUID id and
     * the collapsed (NONE) DTO topology — are validated upstream by
     * {@link MessagingOutputPrecondition}, so the generator trusts
     * that both hold.
     * </p>
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public ReactiveMessagingOutputAdapterGenerator(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and its
     * backing {@code {Entity}PersistenceAdapter} reactive messaging
     * {@code @Component} as a pair of {@link JavaFile}s, in that order.
     *
     * @return the generated port interface and adapter, in that order.
     */
    public List<JavaFile> generate() {

        final CrudOperationSet ops = metadata.operations();
        final ClassName modelType = DomainTypes.domainOf(metadata);
        final TypeName idType = metadata.boxedIdType();

        final List<TypeName> superInterfaces = portSuperInterfaces(ops, modelType, idType);

        final JavaFile portInterface = PortInterfaceEmitter.emit(metadata.packageName(),
            DomainTypes.writeOutputPortSimpleName(metadata), superInterfaces, processorName);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(DomainTypes.persistenceAdapterSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(generatedAnnotation())
            .addSuperinterface(ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata)))
            .addField(publisherField())
            .addMethod(constructor());

        addMethods(builder, ops, modelType, idType);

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

            superInterfaces.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_SAVE, modelType));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasDeleteById()) {

            superInterfaces.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_EXISTS_BY_ID, idType));
        }

        if (ops.hasUpdateById()) {

            superInterfaces
                .add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_UPDATE_BY_ID, idType, modelType));
        }

        if (ops.hasDeleteById()) {

            superInterfaces.add(ParameterizedTypeName.get(R2dbcClassNames.REACTIVE_OUTPUT_PORT_DELETE_BY_ID, idType));
        }
        return superInterfaces;
    }

    private void addMethods(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final ClassName modelType, final TypeName idType) {

        if (ops.hasSave()) {

            builder.addMethod(saveMethod(modelType));
        }

        if (ops.hasExistsById() || ops.hasUpdateById() || ops.hasDeleteById()) {

            builder.addMethod(existsByIdMethod(idType));
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(updateByIdMethod(modelType, idType));
        }

        if (ops.hasDeleteById()) {

            builder.addMethod(deleteByIdMethod(modelType, idType));
        }
    }

    private MethodSpec saveMethod(final ClassName modelType) {

        return MethodSpec.methodBuilder("save")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(modelType))
            .addParameter(ParameterSpec.builder(modelType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T withId = $N.getId() == null ? $N.toBuilder().id($T.randomUUID()).build() : $N",
                modelType, MODEL_PARAM, MODEL_PARAM, ClassName.get(UUID.class), MODEL_PARAM)
            .addStatement(PUBLISH_THEN_RETURN, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                PUBLISHER_FIELD, eventType(CREATED_EVENT_SUFFIX), ReactorClassNames.MONO)
            .build();
    }

    private static MethodSpec existsByIdMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("existsById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Boolean.class)))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.toFlow($T.just($T.TRUE))", ReactorClassNames.REACTOR_FLOW, ReactorClassNames.MONO,
                ClassName.get(Boolean.class))
            .build();
    }

    private MethodSpec updateByIdMethod(final ClassName modelType, final TypeName idType) {

        return MethodSpec.methodBuilder("updateById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(modelType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(modelType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T withId = $N.toBuilder().id(id).build()", modelType, MODEL_PARAM)
            .addStatement(PUBLISH_THEN_RETURN, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                PUBLISHER_FIELD, eventType(UPDATED_EVENT_SUFFIX), ReactorClassNames.MONO)
            .build();
    }

    private MethodSpec deleteByIdMethod(final ClassName modelType, final TypeName idType) {

        return MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.toFlow($T.toFlux($N.publish(new $T($T.builder().id(id)" + ".build()))).then())",
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD,
                eventType(DELETED_EVENT_SUFFIX), modelType)
            .build();
    }

    private static ParameterizedTypeName flowOf(final TypeName element) {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), element);
    }

    private static FieldSpec publisherField() {

        return FieldSpec
            .builder(ReactiveStackClassNames.REACTIVE_EVENT_PUBLISHER_PORT, PUBLISHER_FIELD, Modifier.PRIVATE,
                Modifier.FINAL)
            .build();
    }

    private static MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(ReactiveStackClassNames.REACTIVE_EVENT_PUBLISHER_PORT, PUBLISHER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", PUBLISHER_FIELD, PUBLISHER_FIELD)
            .build();
    }

    private ClassName eventType(final String suffix) {

        return ClassName.get(metadata.packageName() + '.' + EVENT_SUBPACKAGE, metadata.entitySimpleName() + suffix);
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
