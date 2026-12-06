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
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.http.SpringHttpClassNames;

/**
 * Generates the {@code {Entity}OutputPort} {@code @Component} — a driven
 * output adapter that fulfils the entity's write output ports by calling a
 * downstream HTTP service instead of persisting, so a core can run with no
 * database.
 *
 * <p>
 * Emitted when the entity's adapter plan carries the HTTP output adapter
 * and no JPA persistence (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan#hasHttpOutput()}).
 * Each write is turned into a call through the vendor-neutral
 * {@code HttpClientPort} against the logical service named by
 * {@code @CallHttp} — {@code save} to {@code POST}, {@code updateById} to
 * {@code PUT}, {@code deleteById} to {@code DELETE} — so the entity's writes
 * reach the outside world over HTTP without a store. Identity is assigned in
 * the adapter on save, not by a database, matching the distributed-systems
 * practice of application-generated identifiers; the surface is therefore
 * restricted to UUID-keyed entities (enforced by
 * {@link HttpClientOutputPrecondition}).
 * </p>
 *
 * <p>
 * The adapter is expressed in terms of the application <em>domain</em> type
 * ({@link DomainTypes#domainOf}): the entity itself under {@code NONE}, the
 * generated {@code {Entity}Model} under {@code SINGLE} / {@code SPLIT}. The
 * request and response bodies are that domain type; the wire format is the
 * active {@code HttpClientPort} backend's concern, so no serializer leaks
 * into the generated adapter.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new HttpClientOutputAdapterGenerator(metadata, "proc.Name", "billing", "/invoices").generate();
 *
 * // Produces (NONE topology):
 * // @Component
 * // public class InvoiceOutputPort implements OutputPortSave<InvoiceEntity>, ... {
 * //     public InvoiceEntity save(InvoiceEntity model) {
 * //         InvoiceEntity withId = model.getId() == null
 * //             ? model.toBuilder().id(UUID.randomUUID()).build() : model;
 * //         httpClient.send(HttpRequest.of(HttpMethod.POST, "billing", "/invoices", withId), InvoiceEntity.class);
 * //         return withId;
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan
 * @since  0.9.0
 */
public final class HttpClientOutputAdapterGenerator {

    /** The injected HTTP-client field name. */
    private static final String CLIENT_FIELD = "httpClient";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Statement returning the id-stamped model. */
    private static final String RETURN_WITH_ID = "return withId";

    /** Entity metadata supplying names, id type, and operation set. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Logical service name the writes are sent to. */
    private final String service;

    /** Request path appended to the service base URL. */
    private final String path;

    /**
     * Creates a generator for the entity's HTTP-client output adapter.
     *
     * <p>
     * The store-free constraints — an application-assigned UUID id and the
     * collapsed (NONE) DTO topology — are validated upstream by
     * {@link HttpClientOutputPrecondition}, which emits a clean compile
     * error and short-circuits codegen before this generator is
     * constructed. The generator therefore trusts that both hold.
     * </p>
     *
     * @param entityMetadata the entity metadata.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     * @param httpService    the logical service name from {@code @CallHttp}.
     * @param httpPath       the request path from {@code @CallHttp}.
     */
    public HttpClientOutputAdapterGenerator(
        final EntityMetadata entityMetadata, final String processor, final String httpService, final String httpPath) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.service = httpService;
        this.path = httpPath;
    }

    /**
     * Generates the composed {@code {Entity}OutputPort} port interface and its
     * backing {@code {Entity}PersistenceAdapter} HTTP-client {@code @Component}
     * as a pair of {@link JavaFile}s, in that order.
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
            .addField(clientField())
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
            .returns(modelType)
            .addParameter(ParameterSpec.builder(modelType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T withId = $N.getId() == null ? $N.toBuilder().id($T.randomUUID()).build() : $N",
                modelType, MODEL_PARAM, MODEL_PARAM, ClassName.get(UUID.class), MODEL_PARAM)
            .addStatement("$N.send($T.of($T.POST, $S, $S, withId), $T.class)", CLIENT_FIELD,
                SpringHttpClassNames.HTTP_REQUEST, SpringHttpClassNames.HTTP_METHOD, service, path, modelType)
            .addStatement(RETURN_WITH_ID)
            .build();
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

    private MethodSpec updateByIdMethod(final ClassName modelType, final TypeName idType) {

        return MethodSpec.methodBuilder("updateById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(modelType)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(modelType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T withId = $N.toBuilder().id(id).build()", modelType, MODEL_PARAM)
            .addStatement("$N.send($T.of($T.PUT, $S, $S + $S + id, withId), $T.class)", CLIENT_FIELD,
                SpringHttpClassNames.HTTP_REQUEST, SpringHttpClassNames.HTTP_METHOD, service, path, "/", modelType)
            .addStatement(RETURN_WITH_ID)
            .build();
    }

    private MethodSpec deleteByIdMethod(final ClassName modelType, final TypeName idType) {

        return MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("$N.send($T.of($T.DELETE, $S, $S + $S + id, null), $T.class)", CLIENT_FIELD,
                SpringHttpClassNames.HTTP_REQUEST, SpringHttpClassNames.HTTP_METHOD, service, path, "/", modelType)
            .build();
    }

    private static FieldSpec clientField() {

        return FieldSpec.builder(SpringHttpClassNames.HTTP_CLIENT_PORT, CLIENT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    private static MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(SpringHttpClassNames.HTTP_CLIENT_PORT, CLIENT_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", CLIENT_FIELD, CLIENT_FIELD)
            .build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
