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

import com.squareup.javapoet.ClassName;

/**
 * The managed-webhook types the generated code refers to.
 *
 * <p>
 * Centralised so each package-and-name pair is written once: a generator
 * naming a type by inline strings would drift silently from the module that
 * actually publishes it.
 * </p>
 *
 * {@snippet :
 *
 * builder.addSuperinterface(WebhookStackClassNames.MVC_CONTROLLER_WEBHOOK);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookControllerClassGenerator
 * @since  0.9.0
 */
final class WebhookStackClassNames {

    /** The managed-webhook contract package. */
    private static final String WEBHOOK_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.webhook";

    /** The backend-neutral managed-webhook infrastructure package. */
    private static final String WEBHOOK_INFRA_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook";

    /** The managed-webhook web-transport controller-base package. */
    private static final String WEBHOOK_WEB_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.webhook";

    /** The reactive managed-webhook web-transport controller-base package. */
    private static final String WEBHOOK_WEBFLUX_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.webhook";

    /** The tenancy-contract package. */
    private static final String TENANCY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The registry the generated controller reads and writes. */
    static final ClassName SUBSCRIPTION_PORT = ClassName.get(WEBHOOK_CONTRACT_PACKAGE, "WebhookSubscriptionPort");

    /** The reactive registry the generated reactive controller uses. */
    static final ClassName REACTIVE_SUBSCRIPTION_PORT
        = ClassName.get(WEBHOOK_CONTRACT_PACKAGE, "ReactiveWebhookSubscriptionPort");

    /** The policy deciding which endpoints a subscription may name. */
    static final ClassName ENDPOINT_POLICY = ClassName.get(WEBHOOK_CONTRACT_PACKAGE, "WebhookEndpointPolicy");

    /** The delivery record the generated controller reads. */
    static final ClassName DELIVERY_PORT = ClassName.get(WEBHOOK_CONTRACT_PACKAGE, "WebhookDeliveryPort");

    /** The reactive delivery record the generated reactive controller reads. */
    static final ClassName REACTIVE_DELIVERY_PORT
        = ClassName.get(WEBHOOK_CONTRACT_PACKAGE, "ReactiveWebhookDeliveryPort");

    /** The controller base the generated registry controller implements. */
    static final ClassName MVC_CONTROLLER_WEBHOOK
        = ClassName.get(WEBHOOK_WEB_PACKAGE, "MvcControllerWebhookSubscription");

    /** The reactive controller base the generated reactive controller implements. */
    static final ClassName REACTIVE_CONTROLLER_WEBHOOK
        = ClassName.get(WEBHOOK_WEBFLUX_PACKAGE, "ReactiveControllerWebhookSubscription");

    /** The entity types an application offers as managed webhooks. */
    static final ClassName SUBSCRIBABLE_TYPES = ClassName.get(WEBHOOK_INFRA_PACKAGE, "WebhookSubscribableTypes");

    /** The tenant a multi-tenant application scopes each operation by. */
    static final ClassName TENANT_CONTEXT = ClassName.get(TENANCY_CONTRACT_PACKAGE, "TenantContext");

    private WebhookStackClassNames() {

        // Not instantiable
    }
}
