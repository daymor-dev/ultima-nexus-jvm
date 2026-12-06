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

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the reactive {@code {Entity}HistoryController} — a
 * {@code @RestController} serving the entity's audit trail over WebFlux by
 * implementing {@code ReactiveControllerHistory}.
 *
 * <p>
 * The reactive peer of {@link HistoryControllerClassGenerator}, emitted in
 * its place when the entity's adapter plan exposes a reactive REST input.
 * It constructor-injects the neutral {@code ReactiveHistoryPort} the trail
 * is read through and an {@code ObjectProvider<TenantContext>} so a
 * multi-tenant application scopes the trail while a single-tenant one needs
 * no such bean. It maps at the same base path as the entity's REST
 * resource, so the trail is served at {@code {basePath}/{id}/history}
 * without blocking the event loop.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveHistoryControllerClassGenerator gen
 *     = new ReactiveHistoryControllerClassGenerator(metadata, HistoryStrategy.SNAPSHOT, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryStackClassNames
 * @since  0.9.0
 */
public final class ReactiveHistoryControllerClassGenerator {

    /** Suffix forming the generated history-controller class name. */
    private static final String SUFFIX = "HistoryController";

    /** The reactive history-port field name. */
    private static final String HISTORY_PORT_FIELD = "historyPort";

    /** The tenant-context provider field name. */
    private static final String TENANT_PROVIDER_FIELD = "tenantContextProvider";

    /** The {@code @Generated.value} / {@code @RequestMapping.value} attribute name. */
    private static final String VALUE = "value";

    /** JavaPoet format assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** JavaPoet format returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /** Adds the restore route where the entity can be read and replaced over REST. */
    private final HistoryRestoreWeave restore;

    /**
     * Creates a reactive history-controller generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param strategy      what each revision of the entity records.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public ReactiveHistoryControllerClassGenerator(
        final EntityMetadata metadata, final HistoryStrategy strategy, final String processorName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.restore = new HistoryRestoreWeave(metadata, Objects.requireNonNull(strategy, "strategy"));
    }

    /**
     * Generates the reactive history controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ParameterizedTypeName tenantProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, HistoryStackClassNames.TENANT_CONTEXT);

        final HistoryOwnershipGate gate = new HistoryOwnershipGate(metadata);
        final ReactiveServiceOwnershipWeave ownership = new ReactiveServiceOwnershipWeave(metadata);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(superinterface())
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", metadata.restPath())
                .build())
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(
                FieldSpec
                    .builder(HistoryStackClassNames.REACTIVE_HISTORY_PORT, HISTORY_PORT_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build())
            .addField(
                FieldSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constructor(tenantProviderType, gate, ownership))
            .addMethod(getReactiveHistoryPort())
            .addMethod(historyEntityType())
            .addMethod(tenantContext());

        if (gate.applies()) {

            builder.addField(gate.serviceField()).addMethod(reactiveHook(gate));

            if (metadata.owned()) {

                builder.addField(ownership.field()).addField(ownership.policyField());
            }
        }

        if (restore.applies()) {

            restore.weaveMembers(builder, true);
        }
        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec reactiveHook(final HistoryOwnershipGate gate) {

        return MethodSpec.methodBuilder(HistoryOwnershipGate.HOOK)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(ClassName.get("reactor.core.publisher", "Mono"), ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(String.class, "id").addModifiers(Modifier.FINAL).build())
            .addStatement(hookBody(gate))
            .build();
    }

    // A row no subject owns is read through the tenant-confined service alone: there is no ownership policy to
    // resolve a scope from, and asking the registry for one would fail the application's start.
    private CodeBlock hookBody(final HistoryOwnershipGate gate) {

        if (metadata.owned()) {

            return gate.reactiveBody(ReactiveServiceOwnershipWeave.FIELD_NAME,
                ReactiveServiceOwnershipWeave.POLICY_FIELD);
        }
        return gate.reactiveTenantBody();
    }

    private MethodSpec constructor(
        final ParameterizedTypeName tenantProviderType, final HistoryOwnershipGate gate,
        final ReactiveServiceOwnershipWeave ownership) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(HistoryStackClassNames.REACTIVE_HISTORY_PORT, HISTORY_PORT_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, HISTORY_PORT_FIELD, HISTORY_PORT_FIELD)
            .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD);

        if (gate.applies()) {

            constructor.addParameter(gate.serviceParameter())
                .addStatement(ASSIGN_FIELD, HistoryOwnershipGate.SERVICE_FIELD, HistoryOwnershipGate.SERVICE_FIELD);

            if (metadata.owned()) {

                constructor.addParameter(ownership.parameter())
                    .addParameter(ownership.registryParameter())
                    .addStatement(ASSIGN_FIELD, ReactiveServiceOwnershipWeave.FIELD_NAME,
                        ReactiveServiceOwnershipWeave.FIELD_NAME)
                    .addStatement(ownership.policyAssignment());
            }
        }

        if (restore.applies()) {

            restore.weaveConstructor(constructor);
        }
        return constructor.build();
    }

    private TypeName superinterface() {

        if (restore.applies()) {

            return restore.superinterface(true);
        }
        return HistoryStackClassNames.REACTIVE_CONTROLLER_HISTORY;
    }

    private MethodSpec getReactiveHistoryPort() {

        return MethodSpec.methodBuilder("getReactiveHistoryPort")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(HistoryStackClassNames.REACTIVE_HISTORY_PORT)
            .addStatement(RETURN_FIELD, HISTORY_PORT_FIELD)
            .build();
    }

    private MethodSpec historyEntityType() {

        return MethodSpec.methodBuilder("historyEntityType")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(String.class))
            .addStatement("return $S", metadata.entitySimpleName())
            .build();
    }

    private MethodSpec tenantContext() {

        return MethodSpec.methodBuilder("tenantContext")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(HistoryStackClassNames.TENANT_CONTEXT)
            .addStatement("return $N.getIfAvailable()", TENANT_PROVIDER_FIELD)
            .build();
    }
}
