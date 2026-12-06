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
 * Generates the {@code {Entity}HistoryController} — a
 * {@code @RestController} serving the entity's audit trail by
 * implementing {@code MvcControllerHistory}.
 *
 * <p>
 * The controller constructor-injects the neutral {@code HistoryPort} the
 * trail is read through and an {@code ObjectProvider<TenantContext>} so a
 * multi-tenant application scopes the trail while a single-tenant one
 * needs no such bean. It overrides {@code historyEntityType()} with the
 * entity's simple name so the base reads exactly this entity's
 * revisions, and maps at the same base path as the entity's REST
 * resource, so the trail is served at {@code {basePath}/{id}/history}.
 * </p>
 *
 * <p>
 * The injected port is the primary one, which applies the caller's field
 * restrictions before returning a revision — so a generated trail
 * endpoint discloses no more than the entity's own reads do.
 * </p>
 *
 * {@snippet :
 *
 * HistoryControllerClassGenerator gen
 *     = new HistoryControllerClassGenerator(metadata, HistoryStrategy.SNAPSHOT, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryStackClassNames
 * @since  0.9.0
 */
public final class HistoryControllerClassGenerator {

    /** Suffix forming the generated history-controller class name. */
    private static final String SUFFIX = "HistoryController";

    /** The history-port field name. */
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
     * Creates a history-controller generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param strategy      what each revision of the entity records.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public HistoryControllerClassGenerator(
        final EntityMetadata metadata, final HistoryStrategy strategy, final String processorName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.restore = new HistoryRestoreWeave(metadata, Objects.requireNonNull(strategy, "strategy"));
    }

    /**
     * Generates the history controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ParameterizedTypeName tenantProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, HistoryStackClassNames.TENANT_CONTEXT);

        final HistoryOwnershipGate gate = new HistoryOwnershipGate(metadata);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(superinterface())
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", metadata.restPath())
                .build())
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec
                .builder(HistoryStackClassNames.HISTORY_PORT, HISTORY_PORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addField(
                FieldSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constructor(tenantProviderType, gate))
            .addMethod(getHistoryPort())
            .addMethod(historyEntityType())
            .addMethod(tenantContext());

        if (gate.applies()) {

            builder.addField(gate.serviceField()).addMethod(gate.blockingHook());
        }

        if (restore.applies()) {

            restore.weaveMembers(builder, false);
        }
        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec constructor(final ParameterizedTypeName tenantProviderType, final HistoryOwnershipGate gate) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(HistoryStackClassNames.HISTORY_PORT, HISTORY_PORT_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, HISTORY_PORT_FIELD, HISTORY_PORT_FIELD)
            .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD);

        if (gate.applies()) {

            constructor.addParameter(gate.serviceParameter())
                .addStatement(ASSIGN_FIELD, HistoryOwnershipGate.SERVICE_FIELD, HistoryOwnershipGate.SERVICE_FIELD);
        }

        if (restore.applies()) {

            restore.weaveConstructor(constructor);
        }
        return constructor.build();
    }

    private TypeName superinterface() {

        if (restore.applies()) {

            return restore.superinterface(false);
        }
        return HistoryStackClassNames.MVC_CONTROLLER_HISTORY;
    }

    private MethodSpec getHistoryPort() {

        return MethodSpec.methodBuilder("getHistoryPort")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(HistoryStackClassNames.HISTORY_PORT)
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
