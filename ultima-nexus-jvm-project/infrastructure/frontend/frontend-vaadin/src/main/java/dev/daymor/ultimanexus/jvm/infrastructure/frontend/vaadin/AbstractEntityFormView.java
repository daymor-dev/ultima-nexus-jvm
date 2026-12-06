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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.OptionalParameter;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOwnership;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

/**
 * The reusable Vaadin form view a generated {@code {Entity}FormView} extends.
 *
 * <p>
 * This base owns all the form rendering — a text input per editable
 * {@link FrontendFormField} (a drop-down over the related rows for a to-one
 * relationship), a save button, and a cancel button — and reports the
 * entered values as a field-name-to-string map to the create or update handler the
 * generated subclass supplies through {@code super(...)}. The subclass assembles
 * the immutable request record from that map and persists it, so the base needs
 * no entity-specific typing.
 * </p>
 *
 * <p>
 * The form serves both create and edit from one route: it implements
 * {@link HasUrlParameter} for an optional string identifier, so {@code .../form}
 * opens an empty create form and {@code .../form/{id}} loads the identified entity
 * through the supplied loader, populates the inputs, and routes the save to the
 * update handler with that identifier — the create handler runs an insert, the
 * update handler an update, matching the framework's split write ports.
 * </p>
 *
 * <p>
 * A field declared shown with a to-one relationship is visible only while that relationship has a value. Choosing
 * none hides the field and empties it, so a value entered under one relationship is never submitted without it, and
 * a hidden field submits {@code null}.
 * </p>
 *
 * <p>
 * An entity with fields only some roles may write calls
 * {@link #enableRestrictedWrites}: such a field is shown only to a viewer holding
 * one of its roles and marked required where a new record needs it, a viewer who
 * could never complete a create is told why and offered no save, and every
 * submission is checked against the same rules before the handler runs — the form
 * writes in-process, so no serializer guard would refuse it otherwise.
 * </p>
 *
 * {@snippet :
 * @Route("blog-posts/form")
 * public class BlogPostFormView extends AbstractEntityFormView<BlogPostResponse> {
 *
 *     public BlogPostFormView(final BlogPostAccessor accessor) {
 *
 *         super(List.of(new FrontendFormField<>("title", "Title", true, BlogPostResponse::title)),
 *             values -> accessor.create(assemble(values)), (id, values) -> accessor.update(id, assemble(values)),
 *             accessor::findById, () -> UI.getCurrent().navigate(BlogPostListView.class));
 *     }
 * }
 * }
 *
 * @param  <M> the entity model type shown when editing
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
@SuppressWarnings("PMD.EmptyMethodInAbstractClassShouldBeAbstract")
public abstract class AbstractEntityFormView<M> extends VerticalLayout implements HasUrlParameter<String> {

    /** The stable DOM id of the save button, for deterministic render tests. */
    public static final String SAVE_BUTTON_ID = "un-save-button";

    /** Prefix of each input's stable DOM id — the field name is appended. */
    public static final String INPUT_ID_PREFIX = "un-input-";

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** FindBugs pattern for an overridable method called from the constructor. */
    private static final String OVERRIDABLE_IN_CTOR = "MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR";

    /** FindBugs pattern for a transient field left null after deserialization. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /** Justification for calling the header slot factory from the constructor. */
    private static final String SLOT_REASON
        = "The header slot factory is the documented override point; the template-method pattern requires calling "
            + "it once while assembling the view.";

    /** The rendered inputs keyed by field name; each wraps a serializable Vaadin component. */
    private final Map<String, FormInput> inputs = new LinkedHashMap<>();

    /** The layout holding the inputs; a Vaadin component is serializable. */
    private final FormLayout layout = new FormLayout();

    /** The save button, withheld while the viewer cannot complete a create. */
    private final Button save;

    /**
     * The fields rendered by the form, in declaration order. Transient because
     * each field carries a non-serializable value accessor; a view is always
     * reconstructed with its fields rather than restored by deserialization.
     */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The field accessors are non-serializable and are always supplied at construction.")
    private final transient List<FrontendFormField<M>> fields;

    /** The insert handler, invoked on save when creating. */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The write handlers are non-serializable and are always supplied at construction.")
    private final transient SubmitHandler onCreate;

    /** The update handler, invoked on save when editing an identified entity. */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The write handlers are non-serializable and are always supplied at construction.")
    private final transient UpdateHandler onUpdate;

    /** Loads the entity to edit from its string identifier, or {@code null} if absent. */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The loader is non-serializable and is always supplied at construction.")
    private final transient EntityLoader<M> loader;

    /** The identifier of the entity being edited, or {@code null} when creating. */
    private @Nullable String editId;

    /**
     * Decides the owner an owned entity's form submits, supplied by
     * {@link #enableOwnership} only for an owned entity; {@code null} otherwise.
     * Transient because it holds the non-serializable owner accessor.
     */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The owner decision holds a non-serializable accessor and is always re-supplied at "
            + "construction.")
    private transient @Nullable OwnerChoice<M> ownerChoice;

    /**
     * The entity's restricted fields as they apply to the viewer, supplied by
     * {@link #enableRestrictedWrites} only for an entity that has any.
     */
    private @Nullable RestrictedFormGate restrictedWrites;

    /**
     * Builds the form view.
     *
     * @param formFields the fields to render
     * @param onCreate   the handler receiving the entered values on save when creating
     * @param onUpdate   the handler receiving the identifier and entered values on save when editing
     * @param loader     loads the entity to edit from its string identifier
     * @param onCancel   the callback invoked on cancel
     */
    @SuppressWarnings({
        "PMD.ConstructorCallsOverridableMethod", "this-escape"
    })
    @SuppressFBWarnings(value = OVERRIDABLE_IN_CTOR, justification = SLOT_REASON)
    protected AbstractEntityFormView(
        final List<FrontendFormField<M>> formFields, final SubmitHandler onCreate, final UpdateHandler onUpdate,
        final EntityLoader<M> loader, final Runnable onCancel) {

        super();
        this.fields = List.copyOf(formFields);
        this.onCreate = onCreate;
        this.onUpdate = onUpdate;
        this.loader = loader;

        for (final FrontendFormField<M> field: fields) {

            final FormInput input = FormInput.of(field, INPUT_ID_PREFIX + field.name());

            if (!field.editable()) {

                input.lock();
            }
            inputs.put(field.name(), input);
            layout.add(input.component());

            if (field.conditional()) {

                ConditionalFields.onRelationChange(field, inputs, this::applyConditions);
            }
        }
        this.save = new Button(VaadinText.of(UiText.SAVE), event -> submit());
        save.setId(SAVE_BUTTON_ID);
        final Button cancel = new Button(VaadinText.of(UiText.CANCEL), event -> onCancel.run());
        final Component header = createHeader();

        if (header != null) {

            add(header);
        }
        add(layout, new HorizontalLayout(save, cancel));
    }

    /**
     * Loads the identified entity into the form when editing, or clears it for
     * creation. Invoked by Vaadin's router: {@code .../form} passes {@code null}
     * and {@code .../form/{id}} passes the identifier.
     *
     * @param event     the navigation event
     * @param parameter the entity identifier from the route, or {@code null} when creating
     */
    @Override
    public void setParameter(final BeforeEvent event, @OptionalParameter final @Nullable String parameter) {

        this.editId = parameter;
        applyRestrictedWrites();

        if (parameter == null) {

            populate(null);
        } else {

            populate(loader.load(parameter));
        }
    }

    /**
     * Makes the form follow the entity's row ownership. An owned entity's generated
     * form calls this once after {@code super(...)}.
     *
     * <p>
     * The owner is never one of the form's inputs. A shared-role holder is offered
     * the <em>Just me / Everyone</em> choice, starting on <em>Just me</em> for a new
     * row and where the row is for an existing one; everyone else is offered
     * nothing. Either way the owner is added to the submitted values under
     * {@code ownerField}: the choice, or the owner the edited row already carries, so
     * saving never drops or moves the owner.
     * </p>
     *
     * {@snippet :
     *
     * enableOwnership(viewers.currentViewer(), new UiOwnership(Set.of("ADMIN"), true), "owner", Memo::getOwner);
     * }
     *
     * @param viewer     who is filling in the form, resolved while the view is built
     * @param ownership  the entity's ownership rule
     * @param ownerField the name the write assembly reads the owner under
     * @param ownerOf    reads the owner a row carries
     */
    protected final void enableOwnership(
        final UiViewer viewer, final UiOwnership ownership, final String ownerField,
        final Function<M, @Nullable Object> ownerOf) {

        final OwnerChoice<M> decision = new OwnerChoice<>(ownership, viewer, ownerField, ownerOf);
        decision.component().ifPresent(layout::add);
        this.ownerChoice = decision;
    }

    /**
     * Makes the form follow the entity's restricted fields. An entity with fields
     * only some roles may write has its generated form call this once after
     * {@code super(...)}.
     *
     * <p>
     * Hiding a field is a courtesy, never the defence: the form writes in-process,
     * so every submission is also checked against the same rules, and a refused one
     * is reported rather than written.
     * </p>
     *
     * {@snippet :
     *
     * enableRestrictedWrites(new RestrictedFormGate(viewers.currentViewer(), RESTRICTED_WRITES));
     * }
     *
     * @param gate the entity's restricted fields, applied to the viewer filling in the form
     */
    protected final void enableRestrictedWrites(final RestrictedFormGate gate) {

        this.restrictedWrites = gate;
        addComponentAsFirst(gate.notice());
        applyRestrictedWrites();
    }

    /**
     * The id of the record being edited, as the route carries it.
     *
     * <p>
     * What a section added below the form — such as the record's attachment uploads — reads once navigation
     * has completed, so it offers what belongs to the edited record.
     * </p>
     *
     * {@snippet :
     *
     * String id = form.editedId();
     * }
     *
     * @return the id, or {@code null} while a record is created.
     */
    public final @Nullable String editedId() {

        return editId;
    }

    private void applyConditions() {

        ConditionalFields.apply(fields, inputs, this::submits);
    }

    private void applyRestrictedWrites() {

        if (restrictedWrites != null) {

            restrictedWrites.apply(inputs, this::labelOf, editId, save);
        }
        applyConditions();
    }

    private String labelOf(final String name) {

        return fields.stream()
            .filter(field -> field.name().equals(name))
            .map(FrontendFormField::label)
            .findFirst()
            .orElse(name);
    }

    private void submit() {

        final Map<String, @Nullable String> values = currentValues();

        boolean complete = true;

        for (final FormInput input: inputs.values()) {

            complete &= input.complete();
        }

        if (!complete) {

            return;
        }

        if (restrictedWrites != null && !restrictedWrites.admits(values, this::labelOf, editId)) {

            return;
        }

        if (editId == null) {

            onCreate.submit(values);
        } else {

            onUpdate.submit(editId, values);
        }
    }

    /**
     * Builds the header region shown above the form fields.
     *
     * <p>
     * This is a slot: the base returns {@code null} so no header renders by default,
     * and a subclass overrides it to insert a form title or help text without
     * editing the rest of the view, so a user brands a generated form without
     * regenerating it.
     * </p>
     *
     * @return the header component, or {@code null} to render no header
     */
    protected @Nullable Component createHeader() {

        return null;
    }

    /**
     * Populates the form inputs from an existing entity when editing.
     *
     * @param model the entity to read, or {@code null} to clear for creation
     */
    protected final void populate(final @Nullable M model) {

        if (ownerChoice != null) {

            loadOwner(ownerChoice, model);
        }

        for (final FrontendFormField<M> field: fields) {

            final FormInput input = inputs.get(field.name());

            if (input != null && submits(field.name())) {

                populateInput(input, field, model);
            }
        }
        applyConditions();
    }

    private static <M> void loadOwner(final OwnerChoice<M> decision, final @Nullable M model) {

        if (model == null) {

            decision.loadNew();
        } else {

            decision.loadStored(model);
        }
    }

    // A picker's choices are read when the form is opened, so they are the rows the viewer may read now.
    private void populateInput(final FormInput input, final FrontendFormField<M> field, final @Nullable M model) {

        input.reload();

        if (model == null) {

            input.show("");
        } else {

            input.show(renderValue(field.value().apply(model)));
        }
    }

    private Map<String, @Nullable String> currentValues() {

        final Map<String, @Nullable String> values = new LinkedHashMap<>();

        inputs.forEach((name, input) -> {

            if (submits(name)) {

                values.put(name, ConditionalFields.valueOf(fields, inputs, name));
            }
        });

        if (ownerChoice != null) {

            ownerChoice.contribute(values);
        }
        return values;
    }

    private boolean submits(final String field) {

        return restrictedWrites == null || restrictedWrites.submits(field, editId);
    }

    private static String renderValue(final @Nullable Object value) {

        if (value == null) {

            return "";
        }
        return value.toString();
    }

    /**
     * Receives the form's entered values on save when creating.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    public interface SubmitHandler {

        /**
         * Handles the submitted field values, keyed by field name in declaration
         * order. An owned entity's owner is among them, {@code null} for a shared row.
         *
         * @param values the entered values
         */
        void submit(Map<String, @Nullable String> values);
    }

    /**
     * Receives the identifier and the form's entered values on save when editing.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    public interface UpdateHandler {

        /**
         * Handles the update of the identified entity with the submitted values.
         *
         * @param id     the identifier of the entity being edited
         * @param values the entered values, keyed by field name in declaration order
         */
        void submit(String id, Map<String, @Nullable String> values);
    }

    /**
     * Loads the entity to edit from its string route identifier.
     *
     * @param  <M> the entity model type
     * @author     Malcolm Rozé
     * @since      0.9.0
     */
    @FunctionalInterface
    public interface EntityLoader<M> {

        /**
         * Loads the entity identified by the given route parameter.
         *
         * @param  id the string identifier from the route
         * @return    the entity to edit, or {@code null} when none exists
         */
        @Nullable
        M load(String id);
    }
}
