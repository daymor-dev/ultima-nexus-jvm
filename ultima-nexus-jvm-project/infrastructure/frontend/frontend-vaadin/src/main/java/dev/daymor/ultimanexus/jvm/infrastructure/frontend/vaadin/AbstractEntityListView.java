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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.dom.Style;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendActionAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFilterAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendLiveFeed;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendRelationshipAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendRestoreAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendTransitionAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiActionKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiImageRendition;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * The reusable Vaadin list view a generated {@code {Entity}ListView} extends.
 *
 * <p>
 * This base owns all the list rendering — a {@code Grid} of the entity, a column
 * per declared {@link FrontendColumn}, a create button, and a delete action per
 * row — driven entirely through the {@link FrontendDataAccessor} seam, so it
 * renders identically whether the data is reached in-process or over the typed
 * client. A generated subclass supplies only the accessor, the columns, and the
 * navigation callbacks through {@code super(...)}, keeping the generated code
 * thin.
 * </p>
 *
 * {@snippet :
 * @Route("blog-posts")
 * public class BlogPostListView extends AbstractEntityListView<BlogPostResponse, UUID> {
 *
 *     public BlogPostListView(final BlogPostService service) {
 *
 *         super(new BlogPostDataAccessor(service),
 *             List.of(new FrontendColumn<>("title", "Title", BlogPostResponse::title)),
 *             () -> UI.getCurrent().navigate(BlogPostFormView.class),
 *             model -> UI.getCurrent().navigate(BlogPostFormView.class));
 *     }
 * }
 * }
 *
 * @param  <M> the entity model type the grid renders
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
// One slot method per override point plus one enable method per optional control — the method count and the
// number of collaborating seams are the size of the view's documented extension surface, not a decomposition
// smell.
@SuppressWarnings({
    "PMD.EmptyMethodInAbstractClassShouldBeAbstract", "PMD.TooManyMethods", "PMD.CouplingBetweenObjects"
})
public abstract class AbstractEntityListView<M, I> extends VerticalLayout {

    /**
     * The stable DOM id of the entity grid. Tests locate the grid by this id
     * rather than by position, so a generated render test targets it
     * unambiguously even when a page composes more than one grid.
     */
    public static final String GRID_ID = "un-entity-grid";

    /** The stable DOM id of the create button. */
    public static final String CREATE_BUTTON_ID = "un-create-button";

    /**
     * The stable DOM id of the soft-delete trash grid. Present only when the
     * generated view enables restore; tests locate it by this id.
     */
    public static final String DELETED_GRID_ID = "un-deleted-grid";

    /** DOM id of the layout holding the export download controls. */
    public static final String EXPORT_CONTROLS_ID = "un-export-controls";

    /** DOM id of the message shown when the list holds nothing. */
    public static final String EMPTY_STATE_ID = "un-empty-state";

    /** The prefix of every generated export control's label. */
    private static final String EXPORT_LABEL_PREFIX = "Export ";

    /** What the default empty state says. */
    private static final String EMPTY_MESSAGE = "Nothing here yet.";

    /** Space around the empty message, so it does not sit against the toolbar. */
    private static final String EMPTY_PADDING = "var(--lumo-space-xl)";

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** FindBugs pattern for a transient field left null after deserialization. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** FindBugs pattern for an overridable method called from the constructor. */
    private static final String OVERRIDABLE_IN_CTOR = "MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR";

    /** Justification for calling the slot factory methods from the constructor. */
    private static final String SLOT_REASON
        = "The slot factory methods are the documented override points; the template-method pattern requires "
            + "calling them once while assembling the view.";

    /** Justification for the transient soft-delete restore accessor field. */
    private static final String RESTORE_REASON
        = "The restore accessor holds non-serializable collaborators and is optionally supplied after construction.";

    /** Justification for the transient live-feed field and its open subscription. */
    private static final String LIVE_REASON
        = "The live feed and its subscription hold non-serializable resources and are optionally supplied after "
            + "construction; a view is always reconstructed with its feed rather than restored by deserialization.";

    /** The grid presenting the entities; a Vaadin component is serializable. */
    private final Grid<M> grid = new Grid<>();

    /** Holds one download control per format; a Vaadin component is serializable. */
    private final HorizontalLayout exportControls = new HorizontalLayout();

    /** The value columns, retained so a restore grid can render the same shape. */
    private final List<FrontendColumn<M>> valueColumns;

    /**
     * The data operations the view drives. Transient because it holds
     * non-serializable service or client references; a view is always
     * reconstructed with its accessor rather than restored by deserialization,
     * so the field is never read from a deserialized instance.
     */
    @SuppressFBWarnings(
        value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
        justification = "The accessor holds non-serializable collaborators and is always supplied at construction.")
    private final transient FrontendDataAccessor<M, I> accessor;

    /**
     * Renders the optional per-row control columns (transitions, actions,
     * relationships). Transient for the same reason as {@link #accessor} — it holds
     * the non-serializable neutral accessors, always re-supplied at construction.
     */
    @SuppressFBWarnings(
        value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
        justification = "The row-controls renderer holds non-serializable accessors and is rebuilt at construction.")
    private final transient RowControls<M, I> controls;

    /**
     * The soft-delete trash operations, supplied by {@link #enableRestore} only for
     * a restorable entity; {@code null} otherwise. Transient for the same reason as
     * {@link #accessor}.
     */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = RESTORE_REASON)
    private transient @Nullable FrontendRestoreAccessor<M, I> restoreAccessor;

    /** The list's filters, set when the entity declares {@code @ListView(filterable)}. */
    private @Nullable VaadinListFilters<M> filters;

    /**
     * The subscription to the live-update feed, supplied by {@link #enableLive}
     * only when the entity exposes a change stream; {@code null} otherwise.
     * Transient for the same reason as {@link #accessor}.
     */
    @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = LIVE_REASON)
    private transient @Nullable LiveReload live;

    /**
     * Whether the viewer may write a row, supplied by {@link #enableRowGate} only
     * for an owned entity; every row is writable otherwise. Transient for the same
     * reason as {@link #accessor}.
     */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The row rule holds a non-serializable accessor and is always re-supplied at construction.")
    private transient Predicate<M> rowWritable = model -> true;

    /**
     * The grid presenting the soft-deleted entities; created only when restore is
     * enabled. A Vaadin component is serializable.
     */
    private @Nullable Grid<M> deletedGrid;

    /**
     * The empty-state slot component, retained so {@link #refresh()} can toggle its
     * visibility to match whether the grid has rows; {@code null} when the subclass
     * supplies no empty state. A Vaadin component is serializable.
     */
    private final @Nullable Component emptyState;

    /**
     * Builds the list view.
     *
     * @param dataAccessor the data operations backing the list
     * @param columns      the columns to render
     * @param onCreate     the callback navigating to the create form
     * @param onEdit       the per-row callback navigating to the edit form
     */
    @SuppressWarnings({
        "this-escape", "PMD.ConstructorCallsOverridableMethod"
    })
    @SuppressFBWarnings(value = OVERRIDABLE_IN_CTOR, justification = SLOT_REASON)
    protected AbstractEntityListView(
        final FrontendDataAccessor<M, I> dataAccessor, final List<FrontendColumn<M>> columns, final Runnable onCreate,
        final RowAction<M> onEdit) {

        super();
        this.accessor = dataAccessor;
        this.controls = new RowControls<>(dataAccessor::idOf, this::refresh);
        this.valueColumns = List.copyOf(columns);
        grid.setId(GRID_ID);

        for (final FrontendColumn<M> column: valueColumns) {

            grid.addColumn(model -> renderValue(column.value().apply(model)))
                .setHeader(column.header())
                .setAutoWidth(true);
        }
        grid.addComponentColumn(model -> rowActions(model, onEdit)).setHeader("");
        final Button create = new Button(VaadinText.of(UiText.NEW), event -> onCreate.run());
        create.setId(CREATE_BUTTON_ID);
        addSlot(createHeader());
        exportControls.setId(EXPORT_CONTROLS_ID);
        add(createToolbar(create), exportControls, grid);
        this.emptyState = createEmptyState();
        addSlot(emptyState);
    }

    private void addSlot(final @Nullable Component slot) {

        if (slot != null) {

            add(slot);
        }
    }

    /**
     * Builds the header region shown above the toolbar and grid.
     *
     * <p>
     * This is a slot: the base returns {@code null} so no header renders by default,
     * and a generated or hand-written subclass overrides it to insert a title,
     * breadcrumb, or any component without editing the rest of the view. Override
     * points like this let a user brand a generated view without regenerating it.
     * </p>
     *
     * @return the header component, or {@code null} to render no header
     */
    protected @Nullable Component createHeader() {

        return null;
    }

    /**
     * Builds the toolbar region holding the create button and any extra controls.
     *
     * <p>
     * This is a slot: the base returns the create button in a horizontal layout, and
     * a subclass overrides it to add filters, a search box, or bulk actions beside
     * the supplied create button without editing the rest of the view.
     * </p>
     *
     * @param  createButton the create button the base wired to the create callback
     * @return              the toolbar component
     */
    protected Component createToolbar(final Button createButton) {

        return new HorizontalLayout(createButton);
    }

    /**
     * Builds the empty-state region shown when the grid has no rows.
     *
     * <p>
     * This is a slot: the base supplies a plain line of text, and a subclass
     * overrides it to show a call-to-action or an illustration instead. Returning
     * {@code null} renders none. The base toggles the returned component's
     * visibility on each {@link #refresh()} to match whether the grid is empty.
     * </p>
     *
     * <p>
     * A default is supplied rather than left empty because a grid with no rows
     * renders as a header above nothing, which reads as a page that failed to load
     * rather than as a list with nothing in it — the two look identical, and only
     * one of them is worth a user's attention.
     * </p>
     *
     * @return the empty-state component, or {@code null} to render none
     */
    protected @Nullable Component createEmptyState() {

        final Span message = new Span(EMPTY_MESSAGE);
        message.setId(EMPTY_STATE_ID);
        message.setWidthFull();
        message.getStyle().setPadding(EMPTY_PADDING).setTextAlign(Style.TextAlign.CENTER);
        message.getStyle().setColor("var(--lumo-secondary-text-color)");

        return message;
    }

    /**
     * Loads the grid when the view is attached rather than when it is constructed.
     *
     * <p>
     * Fetching data in the constructor would make the view un-instantiable without
     * a reachable backend — a client-bound view could not even be created before
     * its remote service is up — so the initial load is deferred to attach, the
     * point at which the view is actually shown.
     * </p>
     *
     * @param attachEvent the attach event
     */
    @Override
    protected void onAttach(final AttachEvent attachEvent) {

        super.onAttach(attachEvent);
        refresh();

        if (live != null) {

            live.start(attachEvent.getUI(), this::refresh);
        }
    }

    /**
     * Cancels the live subscription when the view is detached, so a closed tab or a
     * navigation away releases the underlying feed connection rather than leaking it.
     *
     * @param detachEvent the detach event
     */
    @Override
    protected void onDetach(final DetachEvent detachEvent) {

        if (live != null) {

            live.stop();
        }
        super.onDetach(detachEvent);
    }

    /**
     * Reloads the grid from the accessor. Generated subclasses call this after a
     * mutation returns to the list.
     */
    protected final void refresh() {

        final List<M> items = rows();
        grid.setItems(items);

        if (filters != null) {

            filters.showing(items.size());
        }

        if (emptyState != null) {

            emptyState.setVisible(items.isEmpty());
            // Hidden together with the message being shown: a header row above the empty-state text
            // would read as a table that lost its rows rather than as one that never had any.
            grid.setVisible(!items.isEmpty());
        }

        if (restoreAccessor != null && deletedGrid != null) {

            deletedGrid.setItems(new ArrayList<>(restoreAccessor.findAllDeleted()));
        }
    }

    /**
     * Adds a lifecycle-transition column driven by the given transition accessor.
     * A state-machine entity's generated view calls this once after
     * {@code super(...)}, so the base owns the rendering while the generated glue
     * only supplies the seam.
     *
     * @param transitions the lifecycle-transition operations for this entity
     */
    protected final void enableTransitions(final FrontendTransitionAccessor<I> transitions) {

        controls.withTransitions(transitions);
        grid.addComponentColumn(controls::transitionColumn).setHeader(VaadinText.of(UiOpsText.TRANSITIONS));
    }

    /**
     * Adds a business-action column driven by the given action accessor. An
     * action-declaring entity's generated view calls this once after
     * {@code super(...)}, so the base owns the rendering while the generated glue
     * only supplies the seam.
     *
     * @param actions the business-action operations for this entity
     */
    protected final void enableActions(final FrontendActionAccessor<I> actions) {

        controls.withActions(actions);
        grid.addComponentColumn(controls::actionColumn).setHeader(VaadinText.of(UiText.ACTIONS));
    }

    /**
     * Adds a relationship link/unlink column driven by the given relationship
     * accessor. An entity whose generated view exposes linkable relationships calls
     * this once after {@code super(...)}, so the base owns the rendering while the
     * generated glue only supplies the seam. Each linkable relationship renders an
     * input for the related entity's id plus a link and an unlink action.
     *
     * @param relationships the relationship link/unlink operations for this entity
     */
    protected final void enableRelationships(final FrontendRelationshipAccessor<I> relationships) {

        controls.withRelationships(relationships);
        grid.addComponentColumn(controls::relationshipColumn).setHeader(VaadinText.of(UiText.RELATIONSHIPS));
    }

    /**
     * Adds a download control per offered export format. An entity declaring
     * {@code @Export} calls this once after {@code super(...)}, so the base
     * owns the rendering while the generated glue only names the formats.
     *
     * <p>
     * Each format renders through the shared neutral-action dispatch, so a
     * download here looks and behaves like every other action in the
     * generated UI. The controls point at the entity's generated export
     * endpoints, which apply the same filter and sort the list shows.
     * </p>
     *
     * @param basePath the entity's endpoint base, such as {@code /companies}
     * @param formats  the file extensions offered, such as {@code csv}
     */
    protected final void enableExports(final String basePath, final List<String> formats) {

        final List<UiAction> actions = new ArrayList<>(formats.size());

        for (final String format: formats) {

            actions.add(new UiAction(EXPORT_LABEL_PREFIX + format.toUpperCase(Locale.ROOT), UiActionKind.EXPORT,
                "export." + format, null, false));
        }

        for (final Component control: UiActionControls.renderAll(actions, Map.of(), basePath)) {

            exportControls.add(control);
        }
    }

    /**
     * Leads every row with the record's picture, read from the entity's image renditions. An entity
     * whose attachment declares {@code image = @ImageRenditions(…)} calls this once after
     * {@code super(...)}, so the base owns the rendering while the generated glue only names the
     * rendition set.
     *
     * <p>
     * Each thumbnail is a {@link VaadinThumbnail}: every rendition offered as a {@code srcset}, loaded
     * lazily, in a box keeping the declared shape. Its alt text is the row's first column — the value
     * the row is known by — or {@code fallbackAlt} when the entity lists no column or the row leaves it
     * empty.
     * </p>
     *
     * {@snippet :
     *
     * enableThumbnails(THUMBNAIL, apiPrefix + "/manifests", "Manifest");
     * }
     *
     * @param rendition    the rendition set and the thumbnail's box
     * @param resourceBase the entity's REST base, API prefix included, such as {@code /api/manifests}
     * @param fallbackAlt  the alt text of a row with no label to describe its picture by
     */
    protected final
        void enableThumbnails(final UiImageRendition rendition, final String resourceBase, final String fallbackAlt) {

        final Grid.Column<M> thumbnails
            = grid.addComponentColumn(model -> thumbnailOf(model, rendition, resourceBase, fallbackAlt))
                .setHeader("")
                .setFlexGrow(0)
                .setAutoWidth(true);
        final List<Grid.Column<M>> order = new ArrayList<>(grid.getColumns());
        order.remove(thumbnails);
        order.addFirst(thumbnails);
        grid.setColumnOrder(order);
    }

    // A row read back from the store always has an identifier; one that does not has no address to read
    // a picture from, so it gets an empty cell rather than a request for "null".
    private Component thumbnailOf(
        final M model, final UiImageRendition rendition, final String resourceBase, final String fallbackAlt) {

        final I id = accessor.idOf(model);

        if (id == null) {

            return new Span();
        }
        return VaadinThumbnail.of(rendition, resourceBase, id, altOf(model, fallbackAlt));
    }

    private String altOf(final M model, final String fallbackAlt) {

        if (valueColumns.isEmpty()) {

            return fallbackAlt;
        }
        final String label = renderValue(valueColumns.getFirst().value().apply(model));

        if (label.isBlank()) {

            return fallbackAlt;
        }
        return label;
    }

    /**
     * Subscribes the view to the entity's live change feed, so the grid reloads in
     * real time when the entity changes anywhere. An entity carrying
     * {@code @ExposeStream} whose frontend requests live updates calls this once
     * after {@code super(...)}, so the base owns the push wiring while the generated
     * glue only supplies the neutral feed.
     *
     * <p>
     * The feed is opened on attach and closed on detach — no connection outlives the
     * view. Each change signal marshals back onto the view's own UI through
     * {@code UI.access} before reloading, and server push is enabled per view so an
     * app with no live entity keeps push off.
     * </p>
     *
     * @param feed the entity's neutral live-update feed
     */
    protected final void enableLive(final FrontendLiveFeed feed) {

        this.live = new LiveReload(feed);
    }

    /**
     * Offers the list's filters: a counted button above the grid, the chosen values as removable chips, and a dialog
     * holding every choice, with the grid reading the rows the selection leaves.
     *
     * <p>
     * Called by the generated list view of an entity declaring {@code @ListView(filterable)}, with the generated
     * filter accessor; the base owns the rendering, as it does for the other optional controls.
     * </p>
     *
     * @param filterAccessor reads the rows a selection leaves and the filters to draw
     */
    protected final void enableFilters(final FrontendFilterAccessor<M> filterAccessor) {

        final VaadinListFilters<M> control = new VaadinListFilters<>(filterAccessor, this::refresh);
        this.filters = control;
        addComponentAtIndex(indexOf(grid), control);
        refresh();
    }

    // Read through the filters when the list offers them, so the rows are narrowed where they are stored.
    private List<M> rows() {

        if (filters == null) {

            return accessor.findAllOrdered();
        }
        return filters.rows();
    }

    /**
     * Adds a soft-delete trash grid driven by the given restore accessor. A
     * restorable entity's generated view calls this once after {@code super(...)},
     * so the base owns the rendering while the generated glue only supplies the
     * seam. The trash grid lists the soft-deleted rows — the same value columns as
     * the live grid — with a per-row restore action; restoring a row removes it from
     * the trash and returns it to the live grid.
     *
     * @param restore the soft-delete trash-and-restore operations for this entity
     */
    protected final void enableRestore(final FrontendRestoreAccessor<M, I> restore) {

        this.restoreAccessor = restore;
        final Grid<M> trash = new Grid<>();
        trash.setId(DELETED_GRID_ID);

        for (final FrontendColumn<M> column: valueColumns) {

            trash.addColumn(model -> renderValue(column.value().apply(model)))
                .setHeader(column.header())
                .setAutoWidth(true);
        }
        trash.addComponentColumn(this::restoreRowAction).setHeader("");
        this.deletedGrid = trash;
        add(new HorizontalLayout(trash));
    }

    private Button restoreRowAction(final M model) {

        return new Button(VaadinText.of(UiOpsText.RESTORE), event -> restoreRow(model));
    }

    private void restoreRow(final M model) {

        final I id = accessor.idOf(model);

        if (id != null && restoreAccessor != null) {

            restoreAccessor.restore(id);
            refresh();
        }
    }

    /**
     * Offers each row's Edit and Delete only where the viewer may write that row. An
     * owned entity's generated view calls this once after {@code super(...)}.
     *
     * <p>
     * The generated view passes the server's rule: the viewer's own rows, and the
     * shared rows when they hold a shared role. A row outside it shows no write
     * action, because the server would answer either one with "not found". The
     * generated view resolves its viewer while it is built — a request — and the
     * rule keeps it, so a later refresh pushed from a background thread, where no
     * principal is bound, gates the same way.
     * </p>
     *
     * {@snippet :
     *
     * final UiViewer viewer = viewers.currentViewer();
     * enableRowGate(memo -> OWNERSHIP.canWrite(viewer, memo.getOwner()));
     * }
     *
     * @param rowWritable whether the viewer may write a row
     */
    protected final void enableRowGate(final Predicate<M> rowWritable) {

        this.rowWritable = rowWritable;
    }

    private HorizontalLayout rowActions(final M model, final RowAction<M> onEdit) {

        if (!rowWritable.test(model)) {

            return new HorizontalLayout();
        }
        final Button edit = new Button(VaadinText.of(UiText.EDIT), event -> onEdit.run(model));
        final Button delete = new Button(VaadinText.of(UiText.DELETE), event -> deleteRow(model));
        return new HorizontalLayout(edit, delete);
    }

    private void deleteRow(final M model) {

        final I id = accessor.idOf(model);

        if (id != null) {

            accessor.deleteById(id);
            refresh();
        }
    }

    private static String renderValue(final Object value) {

        if (value == null) {

            return "";
        }
        return value.toString();
    }

    /**
     * A per-row action receiving the row's entity.
     *
     * @param  <M> the entity model type
     * @author     Malcolm Rozé
     * @since      0.9.0
     */
    @FunctionalInterface
    public interface RowAction<M> {

        /**
         * Performs the action for the given row entity.
         *
         * @param model the row entity
         */
        void run(M model);
    }
}
