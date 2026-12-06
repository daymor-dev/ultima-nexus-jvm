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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientWebhookPlanner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientWebhookPlannerTest {

    /** The method registering a new endpoint. */
    private static final String REGISTER = "registerWebhookSubscription";

    /** The method listing a tenant's endpoints. */
    private static final String LIST = "listWebhookSubscriptions";

    /** The method replaying a failed delivery. */
    private static final String REPLAY = "replayWebhookDelivery";

    /** The method revoking an endpoint. */
    private static final String DELETE = "deleteWebhookSubscription";

    /** The method replacing a lost secret. */
    private static final String ROTATE = "rotateWebhookSecret";

    /** The HTTP method the registry's writes use. */
    private static final String POST = "POST";

    /** The only event type the test configurations offer. */
    private static final String EVENT_TYPE = "Order.CREATED";

    @Test
    void shouldPlanNothingWhenTheEntityOffersNoWebhooks() {

        assertThat(plan(WebhookSubscribableConfig.disabled())).isEmpty();
    }

    @Test
    void shouldPlanTheRegistryOperationsWhenSelfServiceIsOffered() {

        final List<String> names = methodNames(plan(selfService()));

        assertThat(names).contains(REGISTER, LIST, REPLAY, DELETE, ROTATE);
    }

    @Test
    void shouldNotPlanRegistrationWhenSelfServiceIsRefused() {

        final List<String> names = methodNames(plan(provisioned()));

        // An application that provisions subscriptions itself must not offer a client method that creates them.
        assertThat(names).doesNotContain(REGISTER, DELETE, ROTATE);
    }

    @Test
    void shouldStillPlanTheReadsWhenSelfServiceIsRefused() {

        final List<String> names = methodNames(plan(provisioned()));

        // Inspecting and replaying deliveries stays useful even when a consumer cannot create the endpoint.
        assertThat(names).contains(LIST, REPLAY, "listWebhookDeliveries");
    }

    @Test
    void shouldSendTheRequestBodyWhenRegistering() {

        final ClientOperationDescriptor register = operation(plan(selfService()), REGISTER);

        assertThat(register.method()).isEqualTo(POST);
        assertThat(register.requestBodyType()).isEqualTo(ClientClassNames.SUBSCRIPTION_REQUEST);
        assertThat(register.responseType()).isEqualTo(ClientClassNames.WEBHOOK_REGISTRATION);
    }

    @Test
    void shouldDecodeTheOneTimeSecretWhenRotating() {

        final ClientOperationDescriptor rotate = operation(plan(selfService()), ROTATE);

        // The rotation's answer is the only time the new secret is disclosed, so the client must hand it back.
        assertThat(rotate.method()).isEqualTo(POST);
        assertThat(rotate.requestBodyType()).isNull();
        assertThat(rotate.responseType()).isEqualTo(ClientClassNames.WEBHOOK_SECRET);
        assertThat(rotate.elementType()).isNull();
    }

    @Test
    void shouldDecodeTheSubscriptionListWhenListing() {

        final ClientOperationDescriptor list = operation(plan(selfService()), LIST);

        assertThat(list.responseType()).isEqualTo(ClientClassNames.LIST);
        assertThat(list.elementType()).isEqualTo(ClientClassNames.WEBHOOK_SUBSCRIPTION);
    }

    private static List<ClientOperationDescriptor> plan(final WebhookSubscribableConfig config) {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        ClientWebhookPlanner.plan(operations, config);
        return operations;
    }

    private static List<String> methodNames(final List<ClientOperationDescriptor> operations) {

        return operations.stream().map(ClientOperationDescriptor::methodName).toList();
    }

    private static
        ClientOperationDescriptor operation(final List<ClientOperationDescriptor> operations, final String methodName) {

        return operations.stream()
            .filter(operation -> methodName.equals(operation.methodName()))
            .findFirst()
            .orElseThrow();
    }

    private static WebhookSubscribableConfig selfService() {

        return new WebhookSubscribableConfig(true, List.of(EVENT_TYPE), "", true);
    }

    private static WebhookSubscribableConfig provisioned() {

        return new WebhookSubscribableConfig(true, List.of(EVENT_TYPE), "", false);
    }
}
