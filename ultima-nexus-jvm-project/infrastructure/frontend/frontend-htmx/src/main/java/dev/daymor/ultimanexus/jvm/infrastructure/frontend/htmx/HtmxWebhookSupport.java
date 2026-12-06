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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendWebhookAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.WebhookDeliveryView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.WebhookSubscriptionView;

/**
 * Builds the model the htmx subscription-management page renders from.
 *
 * <p>
 * The partial-render peer of the Vaadin page, offering the same three things:
 * which endpoints are registered, how their deliveries have gone, and a
 * replay for one that was abandoned.
 * </p>
 *
 * <p>
 * Selecting an endpoint is a request parameter rather than client state, so
 * the page works with htmx's swap model without needing a component tree.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, Object> model = HtmxWebhookSupport.webhookModel("Webhooks", "/ui/orders", accessor, subscriptionId);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendWebhookAccessor
 * @since  0.9.0
 */
public final class HtmxWebhookSupport {

    /** The Thymeleaf view name of the subscription-management fragment. */
    public static final String WEBHOOK_VIEW = "ultima-nexus-frontend/webhooks";

    /** The model key carrying the page title. */
    private static final String TITLE_KEY = "title";

    /** The model key carrying the route base the page links back to. */
    private static final String BASE_PATH_KEY = "basePath";

    /** The model key carrying the registered endpoints. */
    private static final String SUBSCRIPTIONS_KEY = "subscriptions";

    /** The model key carrying the selected endpoint's deliveries. */
    private static final String DELIVERIES_KEY = "deliveries";

    /** The model key carrying the selected endpoint's identifier. */
    private static final String SELECTED_KEY = "selectedSubscriptionId";

    private HtmxWebhookSupport() {

        // Not instantiable
    }

    /**
     * Builds the model for the management page.
     *
     * @param  title          the page title.
     * @param  basePath       the route base the page links back to.
     * @param  accessor       the neutral read the page is populated from.
     * @param  subscriptionId the selected endpoint, or {@code null} when none
     *                        is selected.
     * @return                the render model.
     */
    public static Map<String, Object> webhookModel(
        final String title, final String basePath, final FrontendWebhookAccessor accessor,
        final @Nullable String subscriptionId) {

        final List<Map<String, Object>> subscriptions = new ArrayList<>();

        for (final WebhookSubscriptionView subscription: accessor.findSubscriptions()) {

            subscriptions.add(subscriptionRow(subscription));
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(TITLE_KEY, title);
        model.put(BASE_PATH_KEY, basePath);
        model.put(SUBSCRIPTIONS_KEY, subscriptions);
        model.put(DELIVERIES_KEY, deliveryRows(accessor, subscriptionId));
        model.put(SELECTED_KEY, selectedOrEmpty(subscriptionId));
        return model;
    }

    private static List<Map<String, Object>> deliveryRows(
        final FrontendWebhookAccessor accessor, final @Nullable String subscriptionId) {

        if (subscriptionId == null || subscriptionId.isBlank()) {

            return List.of();
        }
        final List<Map<String, Object>> deliveries = new ArrayList<>();

        for (final WebhookDeliveryView delivery: accessor.findDeliveries(subscriptionId)) {

            deliveries.add(deliveryRow(delivery));
        }
        return deliveries;
    }

    private static Map<String, Object> subscriptionRow(final WebhookSubscriptionView subscription) {

        final Map<String, Object> rendered = new LinkedHashMap<>();
        rendered.put("id", subscription.id());
        rendered.put("endpoint", subscription.endpoint());
        rendered.put("eventTypes", subscription.eventTypes());
        rendered.put("active", subscription.active());
        rendered.put("description", subscription.description());
        return rendered;
    }

    private static Map<String, Object> deliveryRow(final WebhookDeliveryView delivery) {

        final Map<String, Object> rendered = new LinkedHashMap<>();
        rendered.put("id", delivery.id());
        rendered.put("eventType", delivery.eventType());
        rendered.put("status", delivery.status());
        rendered.put("attempts", delivery.attempts());
        rendered.put("detail", delivery.detail());
        rendered.put("replayable", delivery.replayable());
        return rendered;
    }

    private static String selectedOrEmpty(final @Nullable String subscriptionId) {

        if (subscriptionId == null) {

            return "";
        }
        return subscriptionId;
    }
}
