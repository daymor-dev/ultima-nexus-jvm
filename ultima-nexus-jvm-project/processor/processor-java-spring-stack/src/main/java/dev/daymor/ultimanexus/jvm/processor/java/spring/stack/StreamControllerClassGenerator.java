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
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}StreamController} — a
 * {@code @RestController} that serves the entity's live change feed as a
 * Server-Sent Events endpoint by implementing
 * {@code MvcControllerStream}.
 *
 * <p>
 * The controller constructor-injects the neutral {@code ChangeFeedPort}
 * the stream subscribes to and an {@code ObjectProvider<TenantContext>}
 * so a multi-tenant application scopes the feed while a single-tenant one
 * needs no such bean. It also takes the ownership registry and the caller's
 * ownership-scope resolver, so an {@code @OwnedBy} entity streams only the
 * caller's rows; on a reactive entity it implements
 * {@code ReactiveControllerStream}, on a servlet one {@code MvcControllerStream}. It overrides
 * {@code streamEntityType()} with the
 * entity's simple name so the base can open a feed for exactly this
 * entity, and maps at the same base path as the entity's REST resource so
 * the stream is served at {@code {basePath}/stream}.
 * </p>
 *
 * {@snippet :
 *
 * StreamControllerClassGenerator gen = new StreamControllerClassGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    StreamStackClassNames
 * @since  0.9.0
 */
public final class StreamControllerClassGenerator {

    /** Suffix forming the generated stream-controller class name. */
    private static final String SUFFIX = "StreamController";

    /** The change-feed-port field name. */
    private static final String CHANGE_FEED_PORT_FIELD = "changeFeedPort";

    /** The ownership-registry provider field name. */
    private static final String REGISTRY_PROVIDER_FIELD = "ownershipRegistryProvider";

    /** The ownership-resolver provider field name. */
    private static final String RESOLVER_PROVIDER_FIELD = "ownershipResolverProvider";

    /** The tenant-context provider field name. */
    private static final String TENANT_PROVIDER_FIELD = "tenantContextProvider";

    /** The {@code @Generated.value} / {@code @RequestMapping.value} attribute name. */
    private static final String VALUE = "value";

    /** JavaPoet format returning the value a provider supplies, when it has one. */
    private static final String IF_AVAILABLE = "return $N.getIfAvailable()";

    /** JavaPoet format assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** JavaPoet format returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a stream-controller generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public StreamControllerClassGenerator(final EntityMetadata metadata, final String processorName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the stream controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ParameterizedTypeName tenantProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, StreamStackClassNames.TENANT_CONTEXT);

        final boolean reactive = metadata.adapterPlan().isReactive();
        final ClassName resolverType = resolverType(reactive);
        final ParameterizedTypeName registryProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, StreamStackClassNames.OWNERSHIP_REGISTRY);
        final ParameterizedTypeName resolverProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, resolverType);

        final TypeSpec type = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(controllerBase(reactive))
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", metadata.restPath())
                .build())
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(
                FieldSpec
                    .builder(StreamStackClassNames.CHANGE_FEED_PORT, CHANGE_FEED_PORT_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build())
            .addField(
                FieldSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(registryProviderType, REGISTRY_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addField(FieldSpec.builder(resolverProviderType, RESOLVER_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addMethod(constructor(tenantProviderType, registryProviderType, resolverProviderType))
            .addMethod(getChangeFeedPort())
            .addMethod(streamEntityType())
            .addMethod(tenantContext())
            .addMethod(provided("ownershipRegistry", StreamStackClassNames.OWNERSHIP_REGISTRY, REGISTRY_PROVIDER_FIELD))
            .addMethod(provided(resolverMethod(reactive), resolverType, RESOLVER_PROVIDER_FIELD))
            .build();

        return JavaFile.builder(metadata.packageName(), type).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec constructor(
        final ParameterizedTypeName tenantProviderType, final ParameterizedTypeName registryProviderType,
        final ParameterizedTypeName resolverProviderType) {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(StreamStackClassNames.CHANGE_FEED_PORT, CHANGE_FEED_PORT_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, CHANGE_FEED_PORT_FIELD, CHANGE_FEED_PORT_FIELD)
            .addParameter(ParameterSpec.builder(registryProviderType, REGISTRY_PROVIDER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(resolverProviderType, RESOLVER_PROVIDER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD)
            .addStatement(ASSIGN_FIELD, REGISTRY_PROVIDER_FIELD, REGISTRY_PROVIDER_FIELD)
            .addStatement(ASSIGN_FIELD, RESOLVER_PROVIDER_FIELD, RESOLVER_PROVIDER_FIELD)
            .build();
    }

    private MethodSpec getChangeFeedPort() {

        return MethodSpec.methodBuilder("getChangeFeedPort")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(StreamStackClassNames.CHANGE_FEED_PORT)
            .addStatement(RETURN_FIELD, CHANGE_FEED_PORT_FIELD)
            .build();
    }

    private MethodSpec streamEntityType() {

        return MethodSpec.methodBuilder("streamEntityType")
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
            .returns(StreamStackClassNames.TENANT_CONTEXT)
            .addStatement(IF_AVAILABLE, TENANT_PROVIDER_FIELD)
            .build();
    }

    private static ClassName resolverType(final boolean reactive) {

        if (reactive) {

            return StreamStackClassNames.REACTIVE_SCOPE_RESOLVER;
        }
        return StreamStackClassNames.OWNERSHIP_RESOLVER;
    }

    private static ClassName controllerBase(final boolean reactive) {

        if (reactive) {

            return StreamStackClassNames.REACTIVE_CONTROLLER_STREAM;
        }
        return StreamStackClassNames.MVC_CONTROLLER_STREAM;
    }

    private static String resolverMethod(final boolean reactive) {

        if (reactive) {

            return "ownershipScopeResolver";
        }
        return "ownershipResolver";
    }

    private MethodSpec provided(final String name, final ClassName type, final String providerField) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement(IF_AVAILABLE, providerField)
            .build();
    }
}
