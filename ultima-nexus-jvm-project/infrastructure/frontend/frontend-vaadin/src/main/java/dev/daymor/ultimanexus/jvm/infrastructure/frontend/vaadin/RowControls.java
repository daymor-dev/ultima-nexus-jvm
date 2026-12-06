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

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendActionAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendRelationshipAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendTransitionAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;

/**
 * Renders the optional per-row control columns a generated list view exposes —
 * lifecycle transitions, business actions, and relationship link/unlink — over the
 * neutral seams, keeping {@link AbstractEntityListView} focused on the core grid.
 *
 * <p>
 * Each column is driven by one neutral accessor and shares the owning view's
 * row-id resolution and its post-mutation refresh, supplied at construction. A
 * column is rendered only when its accessor is present, so an entity that declares
 * none pays for none.
 * </p>
 *
 * {@snippet :
 * RowControls<OrderResponse, UUID> controls = new RowControls<>(model -> accessor.idOf(model), this::refresh);
 *
 * controls.withTransitions(transitionAccessor);
 * grid.addComponentColumn(controls::transitionColumn).setHeader(VaadinText.of(UiOpsText.TRANSITIONS));
 * }
 *
 * @param  <M> the entity model type the row renders
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
final class RowControls<M, I> implements Serializable {

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** The SpotBugs bug pattern suppressed on every transient collaborator field in this class. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** The SpotBugs late-initialization pattern for the optional column accessors. */
    private static final String LATE_INIT = "UWF_FIELD_NOT_INITIALIZED_IN_CONSTRUCTOR";

    /** Justification shared by the constructor-supplied non-serializable collaborators. */
    private static final String TRANSIENT_REASON
        = "The accessor holds non-serializable collaborators and is always supplied at construction.";

    /**
     * Justification for the optional column accessors: each is registered by its
     * {@code with*} method before its column is added to the grid, so it is never
     * dereferenced before assignment.
     */
    private static final String LATE_INIT_REASON
        = "Each optional accessor is set by its with* method before its column renderer is registered.";

    /** Resolves a row's identifier from its model. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = TRANSIENT_REASON)
    private final transient Function<M, I> idOf;

    /** Reloads the grid after a mutation. */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = TRANSIENT_REASON)
    private final transient Runnable refresh;

    /** The lifecycle-transition operations, or {@code null} when the entity has no state machine. */
    @SuppressFBWarnings(value = {
        TRANSIENT_FIELD, LATE_INIT
    }, justification = LATE_INIT_REASON)
    private transient FrontendTransitionAccessor<I> transitions;

    /** The business-action operations, or {@code null} when the entity declares none renderable. */
    @SuppressFBWarnings(value = {
        TRANSIENT_FIELD, LATE_INIT
    }, justification = LATE_INIT_REASON)
    private transient FrontendActionAccessor<I> actions;

    /** The relationship link/unlink operations, or {@code null} when the entity has none linkable. */
    @SuppressFBWarnings(value = {
        TRANSIENT_FIELD, LATE_INIT
    }, justification = LATE_INIT_REASON)
    private transient FrontendRelationshipAccessor<I> relationships;

    /**
     * Creates a row-control renderer bound to the owning view's row-id resolution
     * and refresh.
     *
     * @param idOf    resolves a row's identifier from its model
     * @param refresh reloads the grid after a mutation
     */
    RowControls(final Function<M, I> idOf, final Runnable refresh) {

        this.idOf = idOf;
        this.refresh = refresh;
    }

    /**
     * Registers the transition accessor backing the transition column.
     *
     * @param transitionAccessor the lifecycle-transition operations
     */
    void withTransitions(final FrontendTransitionAccessor<I> transitionAccessor) {

        this.transitions = transitionAccessor;
    }

    /**
     * Registers the action accessor backing the action column.
     *
     * @param actionAccessor the business-action operations
     */
    void withActions(final FrontendActionAccessor<I> actionAccessor) {

        this.actions = actionAccessor;
    }

    /**
     * Registers the relationship accessor backing the relationship column.
     *
     * @param relationshipAccessor the relationship link/unlink operations
     */
    void withRelationships(final FrontendRelationshipAccessor<I> relationshipAccessor) {

        this.relationships = relationshipAccessor;
    }

    /**
     * Renders the transition-control cell for the given row.
     *
     * @param  model the row model
     * @return       a layout of a button per event legal from the row's state
     */
    HorizontalLayout transitionColumn(final M model) {

        final HorizontalLayout layout = new HorizontalLayout();
        final I id = idOf.apply(model);

        if (id != null) {

            for (final String event: transitions.availableTransitions(id)) {

                layout.add(transitionButton(id, event));
            }
        }
        return layout;
    }

    private Button transitionButton(final I id, final String event) {

        return new Button(event, click -> fire(id, event));
    }

    /**
     * Renders the business-action cell for the given row.
     *
     * @param  model the row model
     * @return       a layout of a button per renderable business action
     */
    HorizontalLayout actionColumn(final M model) {

        final HorizontalLayout layout = new HorizontalLayout();
        final I id = idOf.apply(model);

        if (id != null) {

            final List<UiAction> available = actions.availableActions();
            final Map<String, Runnable> handlers = new LinkedHashMap<>(available.size());

            for (final UiAction action: available) {

                final String operation = action.operationId();

                if (operation != null) {

                    handlers.put(operation, () -> invoke(id, operation));
                }
            }
            UiActionControls.renderAll(available, handlers, "").forEach(layout::add);
        }
        return layout;
    }

    /**
     * Renders the relationship link/unlink cell for the given row.
     *
     * @param  model the row model
     * @return       a layout of an id input plus link and unlink controls per relation
     */
    VerticalLayout relationshipColumn(final M model) {

        final VerticalLayout layout = new VerticalLayout();
        layout.setPadding(false);
        layout.setSpacing(false);
        final I id = idOf.apply(model);

        if (id != null) {

            for (final String relation: relationships.linkableRelations()) {

                layout.add(relationshipControl(id, relation));
            }
        }
        return layout;
    }

    private HorizontalLayout relationshipControl(final I id, final String relation) {

        final TextField targetId = new TextField();
        targetId.setPlaceholder(relation + " id");
        final Button link = new Button("Link " + relation, click -> link(id, relation, targetId.getValue()));
        final Button unlink = new Button("Unlink " + relation, click -> unlink(id, relation, targetId.getValue()));
        return new HorizontalLayout(targetId, link, unlink);
    }

    private void fire(final I id, final String event) {

        transitions.fire(id, event);
        refresh.run();
    }

    private void invoke(final I id, final String action) {

        actions.invoke(id, action);
        refresh.run();
    }

    private void link(final I id, final String relation, final String targetId) {

        relationships.link(id, relation, targetId);
        refresh.run();
    }

    private void unlink(final I id, final String relation, final String targetId) {

        relationships.unlink(id, relation, targetId);
        refresh.run();
    }
}
