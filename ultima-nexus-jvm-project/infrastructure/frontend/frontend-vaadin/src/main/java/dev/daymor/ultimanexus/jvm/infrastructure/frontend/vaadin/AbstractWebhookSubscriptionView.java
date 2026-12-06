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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.io.Serial;
import java.util.List;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendWebhookAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.WebhookDeliveryView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.WebhookSubscriptionView;

/**
 * The page a tenant administrator manages their own webhooks on.
 *
 * <p>
 * Selecting an endpoint shows how its deliveries have gone, and an abandoned
 * one can be replayed. That action is why the page exists: without it a
 * dead-lettered delivery is a dead end, and the operator has no way to
 * recover the events a broken endpoint missed.
 * </p>
 *
 * <p>
 * The signing secret is never shown. This is a management surface, not a way
 * to recover a lost credential — a consumer who loses theirs rotates it.
 * </p>
 *
 * {@snippet :
 *
 * @Route("webhooks")
 * public class OrderWebhookView extends AbstractWebhookSubscriptionView {
 *
 *     public OrderWebhookView(WebhookAccessor accessor) {
 *
 *         super(accessor);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendWebhookAccessor
 * @since  0.9.0
 */
public abstract class AbstractWebhookSubscriptionView extends VerticalLayout {

    /** The stable DOM id of the subscription grid, for tests and styling. */
    public static final String SUBSCRIPTION_GRID_ID = "un-webhook-subscription-grid";

    /** The stable DOM id of the delivery grid, for tests and styling. */
    public static final String DELIVERY_GRID_ID = "un-webhook-delivery-grid";

    /** The label of the column and button that requeue an abandoned delivery. */
    private static final String REPLAY_LABEL = "Replay";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** FindBugs pattern for a transient field left null after deserialization. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** Justification for the transient seams a view is always reconstructed with rather than deserialized. */
    private static final String RECONSTRUCTED_REASON
        = "The field holds non-serializable collaborators or selection state; a webhook page is always "
            + "reconstructed with its accessor rather than restored by deserialization, so the field is never read "
            + "from a deserialized instance.";

    /** The grid of endpoints the tenant has registered. */
    private final Grid<WebhookSubscriptionView> subscriptions = new Grid<>();

    /** The grid of deliveries for the selected endpoint. */
    private final Grid<WebhookDeliveryView> deliveries = new Grid<>();

    /** The neutral read and replay the page acts through. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private final transient FrontendWebhookAccessor accessor;

    /** The endpoint whose deliveries are shown, or {@code null} when none is selected. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private transient @Nullable String selectedSubscriptionId;

    /**
     * Creates the management page over the neutral accessor.
     *
     * @param webhookAccessor the read and replay seam.
     */
    @SuppressWarnings({
        "this-escape", "PMD.ConstructorCallsOverridableMethod"
    })
    protected AbstractWebhookSubscriptionView(final FrontendWebhookAccessor webhookAccessor) {

        super();
        this.accessor = webhookAccessor;
        subscriptions.setId(SUBSCRIPTION_GRID_ID);
        subscriptions.addColumn(WebhookSubscriptionView::endpoint)
            .setHeader(VaadinText.of(UiOpsText.ENDPOINT))
            .setAutoWidth(true);
        subscriptions.addColumn(WebhookSubscriptionView::eventTypes)
            .setHeader(VaadinText.of(UiOpsText.EVENTS))
            .setAutoWidth(true);
        subscriptions.addColumn(WebhookSubscriptionView::active)
            .setHeader(VaadinText.of(UiOpsText.ACTIVE))
            .setAutoWidth(true);
        subscriptions.addColumn(WebhookSubscriptionView::description)
            .setHeader(VaadinText.of(UiText.DESCRIPTION))
            .setAutoWidth(true);
        subscriptions.asSingleSelect().addValueChangeListener(event -> select(event.getValue()));

        deliveries.setId(DELIVERY_GRID_ID);
        deliveries.addColumn(WebhookDeliveryView::eventType)
            .setHeader(VaadinText.of(UiOpsText.EVENT))
            .setAutoWidth(true);
        deliveries.addColumn(WebhookDeliveryView::status).setHeader(VaadinText.of(UiText.STATUS)).setAutoWidth(true);
        deliveries.addColumn(WebhookDeliveryView::attempts)
            .setHeader(VaadinText.of(UiOpsText.ATTEMPTS))
            .setAutoWidth(true);
        deliveries.addColumn(WebhookDeliveryView::detail).setHeader(VaadinText.of(UiText.DETAIL)).setAutoWidth(true);
        deliveries.addComponentColumn(this::replayButton).setHeader(REPLAY_LABEL).setAutoWidth(true);

        add(subscriptions, deliveries);
        refresh();
    }

    /**
     * Reloads the registered endpoints and the selected endpoint's
     * deliveries.
     */
    protected final void refresh() {

        subscriptions.setItems(accessor.findSubscriptions());
        refreshDeliveries();
    }

    private void select(final @Nullable WebhookSubscriptionView subscription) {

        selectedSubscriptionId = idOf(subscription);
        refreshDeliveries();
    }

    private static @Nullable String idOf(final @Nullable WebhookSubscriptionView subscription) {

        if (subscription == null) {

            return null;
        }
        return subscription.id();
    }

    private void refreshDeliveries() {

        final String current = selectedSubscriptionId;

        if (current == null) {

            deliveries.setItems(List.of());
            return;
        }
        deliveries.setItems(accessor.findDeliveries(current));
    }

    private Button replayButton(final WebhookDeliveryView delivery) {

        final Button replay = new Button(REPLAY_LABEL, event -> {

            accessor.replayDelivery(delivery.id());
            refreshDeliveries();
        });
        // Only an abandoned delivery is one the pipeline will not retry on its own, so offering the action on a
        // delivery still in flight would invite an operator to duplicate a send that was already going to happen.
        replay.setEnabled(delivery.replayable());
        return replay;
    }
}
