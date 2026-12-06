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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.shared.communication.PushMode;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendHistoryAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendLiveFeed;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;

/**
 * The read-only audit-trail timeline a generated {@code {Entity}HistoryView}
 * subclasses.
 *
 * <p>
 * The history peer of {@link AbstractEntityListView}, and deliberately far
 * simpler: an audit trail is read, never edited, so this base renders one
 * {@code Grid} of an entity's recorded revisions — newest first — with no
 * create, edit, or delete controls. The rows come through the neutral
 * {@link FrontendHistoryAccessor} seam, so the same view renders whether the
 * trail is read in-process (the {@code ServiceBinding} case) or over the
 * typed client (the {@code ClientBinding} case).
 * </p>
 *
 * <p>
 * The entity whose trail is shown is taken from the route parameter: the view
 * is mapped at {@code {route}/:id/history}, and {@link HasUrlParameter}
 * delivers the id to the timeline before it renders. The trail is keyed by the
 * id in its recorded text form, the same shape the audit trail stores and every
 * other history surface reads. When the entity also exposes a live change feed,
 * {@link #enableLive} wires the timeline to reload as new revisions are
 * recorded, reusing the same attach/detach subscription lifecycle the list view
 * uses so no feed connection outlives the view.
 * </p>
 *
 * {@snippet :
 * @Route("orders/:id/history")
 * public class OrderHistoryView extends AbstractEntityHistoryView {
 *
 *     public OrderHistoryView(final OrderHistoryFrontendAccessor accessor) {
 *
 *         super(accessor);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AbstractEntityListView
 * @see    FrontendHistoryAccessor
 * @since  0.9.0
 */
public abstract class AbstractEntityHistoryView extends VerticalLayout implements HasUrlParameter<String> {

    /** The stable DOM id of the timeline grid, for tests and styling. */
    public static final String HISTORY_GRID_ID = "un-history-grid";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** FindBugs pattern for a transient field left null after deserialization. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** Justification for the transient seams a view is always reconstructed with rather than deserialized. */
    private static final String RECONSTRUCTED_REASON
        = "The field holds non-serializable collaborators or route state; a timeline is always reconstructed with "
            + "its accessor and route rather than restored by deserialization, so the field is never read from a "
            + "deserialized instance.";

    /** The grid of recorded revisions, newest first. */
    private final Grid<HistoryRevisionView> grid = new Grid<>();

    /** The neutral read the timeline is populated from. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private final transient FrontendHistoryAccessor<String> accessor;

    /** The current subscription to the entity's live feed, or {@code null} when live updates are off. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private final transient AtomicReference<FrontendLiveFeed.@Nullable LiveSubscription> liveSubscription
        = new AtomicReference<>();

    /** The live-update feed, supplied by {@link #enableLive} only when the entity exposes one. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private transient @Nullable FrontendLiveFeed liveFeed;

    /** The entity whose trail is shown, taken from the route before the view renders. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RECONSTRUCTED_REASON)
    private transient @Nullable String entityId;

    /**
     * Creates a timeline over the given accessor.
     *
     * @param historyAccessor the neutral audit-trail read.
     */
    @SuppressWarnings({
        "this-escape", "PMD.ConstructorCallsOverridableMethod"
    })
    protected AbstractEntityHistoryView(final FrontendHistoryAccessor<String> historyAccessor) {

        super();
        this.accessor = historyAccessor;
        grid.setId(HISTORY_GRID_ID);
        grid.addColumn(HistoryRevisionView::revision).setHeader(VaadinText.of(UiOpsText.REVISION)).setAutoWidth(true);
        grid.addColumn(revision -> revision.kind().name())
            .setHeader(VaadinText.of(UiOpsText.CHANGE))
            .setAutoWidth(true);
        grid.addColumn(AbstractEntityHistoryView::changedByOrSystem).setHeader("By").setAutoWidth(true);
        grid.addColumn(revision -> String.valueOf(revision.changedAt()))
            .setHeader(VaadinText.of(UiOpsText.WHEN))
            .setAutoWidth(true);
        grid.addColumn(AbstractEntityHistoryView::renderState)
            .setHeader(VaadinText.of(UiOpsText.STATE))
            .setAutoWidth(true);
        add(grid);
    }

    /**
     * Receives the audited entity's id from the {@code :id} route segment.
     *
     * @param event     the navigation event.
     * @param parameter the id of the audited entity, as text.
     */
    @Override
    public void setParameter(final BeforeEvent event, final String parameter) {

        this.entityId = parameter;
    }

    /**
     * Subscribes the timeline to the entity's live change feed, so it reloads
     * as new revisions are recorded. Wired by the generated view only when the
     * entity exposes a feed.
     *
     * @param feed the entity's neutral live-update feed.
     */
    protected final void enableLive(final FrontendLiveFeed feed) {

        this.liveFeed = feed;
    }

    /**
     * Reloads the timeline from the accessor. Called on attach and on each
     * live change.
     */
    protected final void refresh() {

        if (entityId == null) {

            grid.setItems(List.of());
            return;
        }
        grid.setItems(new ArrayList<>(accessor.findRevisions(entityId)));
    }

    @Override
    protected void onAttach(final AttachEvent attachEvent) {

        super.onAttach(attachEvent);
        refresh();
        startLive(attachEvent.getUI());
    }

    @Override
    protected void onDetach(final DetachEvent detachEvent) {

        stopLive();
        super.onDetach(detachEvent);
    }

    private void startLive(final UI ui) {

        if (liveFeed == null || liveSubscription.get() != null) {

            return;
        }

        if (ui.getPushConfiguration().getPushMode() == PushMode.DISABLED) {

            ui.getPushConfiguration().setPushMode(PushMode.AUTOMATIC);
        }
        liveSubscription.set(liveFeed.subscribe(() -> ui.access(this::refresh)));
    }

    private void stopLive() {

        final FrontendLiveFeed.LiveSubscription subscription = liveSubscription.getAndSet(null);

        if (subscription != null) {

            subscription.cancel();
        }
    }

    private static String changedByOrSystem(final HistoryRevisionView revision) {

        final String changedBy = revision.changedBy();

        if (changedBy == null) {

            return "system";
        }
        return changedBy;
    }

    private static String renderState(final HistoryRevisionView revision) {

        return revision.state()
            .entrySet()
            .stream()
            .map(field -> field.getKey() + "=" + field.getValue())
            .collect(Collectors.joining(", "));
    }
}
