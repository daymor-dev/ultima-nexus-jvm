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

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}WebhookController} — the self-service
 * registry external consumers manage their subscriptions through.
 *
 * <p>
 * One is emitted per entity that offers managed webhooks, mounted under that
 * entity's own request path so a consumer's subscription endpoints sit beside
 * the resource they concern.
 * </p>
 *
 * <p>
 * The controller constructor-injects the neutral registry and delivery ports
 * plus an {@code ObjectProvider<TenantContext>}, so a multi-tenant
 * application scopes every operation while a single-tenant one needs no such
 * bean at all.
 * </p>
 *
 * {@snippet :
 *
 * WebhookControllerClassGenerator gen
 *     = new WebhookControllerClassGenerator("com.example", "Order", "/orders", false, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookStackClassNames
 * @since  0.9.0
 */
public final class WebhookControllerClassGenerator {

    /** Suffix forming the generated controller class name. */
    private static final String SUFFIX = "WebhookController";

    /** The subscription-registry field name. */
    private static final String SUBSCRIPTION_FIELD = "webhookSubscriptionPort";

    /** The delivery-record field name. */
    private static final String DELIVERY_FIELD = "webhookDeliveryPort";

    /** The endpoint-policy field name. */
    private static final String POLICY_FIELD = "webhookEndpointPolicy";

    /** The tenant-context provider field name. */
    private static final String TENANT_PROVIDER_FIELD = "tenantContextProvider";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** JavaPoet format assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** JavaPoet format returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** JavaPoet format returning a string literal. */
    private static final String RETURN_LITERAL = "return $S";

    /** The tenant a single-tenant deployment reports. */
    private static final String NO_TENANT = "";

    /** The package the generated controller is emitted into. */
    private final String packageName;

    /** The simple name of the entity offering webhooks. */
    private final String entitySimpleName;

    /** The request path the registry is mounted under. */
    private final String basePath;

    /** Whether the reactive controller is emitted rather than the blocking one. */
    private final boolean reactive;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a registry-controller generator for one entity.
     *
     * @param packageName      the package to emit into.
     * @param entitySimpleName the entity's simple name.
     * @param basePath         the request path the registry is mounted under.
     * @param reactive         whether to emit the reactive controller.
     * @param processorName    the canonical processor name for
     *                         {@code @Generated}.
     */
    public WebhookControllerClassGenerator(
        final String packageName, final String entitySimpleName, final String basePath, final boolean reactive,
        final String processorName) {

        this.packageName = Objects.requireNonNull(packageName, "packageName");
        this.entitySimpleName = Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        this.basePath = Objects.requireNonNull(basePath, "basePath");
        this.reactive = reactive;
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the registry controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ParameterizedTypeName tenantProviderType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, WebhookStackClassNames.TENANT_CONTEXT);
        final ClassName subscriptionType = subscriptionPortType();
        final ClassName deliveryType = deliveryPortType();

        final TypeSpec type = TypeSpec.classBuilder(entitySimpleName + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(baseType())
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(
                AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", basePath).build())
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(subscriptionType, SUBSCRIPTION_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(deliveryType, DELIVERY_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec
                .builder(WebhookStackClassNames.ENDPOINT_POLICY, POLICY_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addField(
                FieldSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constructor(subscriptionType, deliveryType, tenantProviderType))
            .addMethod(accessor(subscriptionAccessorName(), subscriptionType, SUBSCRIPTION_FIELD))
            .addMethod(accessor(deliveryAccessorName(), deliveryType, DELIVERY_FIELD))
            .addMethod(accessor("getWebhookEndpointPolicy", WebhookStackClassNames.ENDPOINT_POLICY, POLICY_FIELD))
            .addMethod(tenant())
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private ClassName baseType() {

        if (reactive) {

            return WebhookStackClassNames.REACTIVE_CONTROLLER_WEBHOOK;
        }
        return WebhookStackClassNames.MVC_CONTROLLER_WEBHOOK;
    }

    private ClassName subscriptionPortType() {

        if (reactive) {

            return WebhookStackClassNames.REACTIVE_SUBSCRIPTION_PORT;
        }
        return WebhookStackClassNames.SUBSCRIPTION_PORT;
    }

    private ClassName deliveryPortType() {

        if (reactive) {

            return WebhookStackClassNames.REACTIVE_DELIVERY_PORT;
        }
        return WebhookStackClassNames.DELIVERY_PORT;
    }

    private String subscriptionAccessorName() {

        if (reactive) {

            return "getReactiveWebhookSubscriptionPort";
        }
        return "getWebhookSubscriptionPort";
    }

    private String deliveryAccessorName() {

        if (reactive) {

            return "getReactiveWebhookDeliveryPort";
        }
        return "getWebhookDeliveryPort";
    }

    private MethodSpec constructor(
        final ClassName subscriptionType, final ClassName deliveryType,
        final ParameterizedTypeName tenantProviderType) {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                ParameterSpec.builder(subscriptionType, SUBSCRIPTION_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(deliveryType, DELIVERY_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(WebhookStackClassNames.ENDPOINT_POLICY, POLICY_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(
                ParameterSpec.builder(tenantProviderType, TENANT_PROVIDER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, SUBSCRIPTION_FIELD, SUBSCRIPTION_FIELD)
            .addStatement(ASSIGN_FIELD, DELIVERY_FIELD, DELIVERY_FIELD)
            .addStatement(ASSIGN_FIELD, POLICY_FIELD, POLICY_FIELD)
            .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD)
            .build();
    }

    private static MethodSpec accessor(final String name, final ClassName returnType, final String field) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(RETURN_FIELD, field)
            .build();
    }

    private static MethodSpec tenant() {

        return MethodSpec.methodBuilder("getTenant")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(String.class))
            .addStatement("final $T context = $N.getIfAvailable()", WebhookStackClassNames.TENANT_CONTEXT,
                TENANT_PROVIDER_FIELD)
            .beginControlFlow("if (context == null)")
            .addStatement(RETURN_LITERAL, NO_TENANT)
            .endControlFlow()
            .addStatement("final $T tenant = context.getCurrentTenantId()", ClassName.get(String.class))
            .beginControlFlow("if (tenant == null)")
            .addStatement(RETURN_LITERAL, NO_TENANT)
            .endControlFlow()
            .addStatement("return tenant")
            .build();
    }
}
