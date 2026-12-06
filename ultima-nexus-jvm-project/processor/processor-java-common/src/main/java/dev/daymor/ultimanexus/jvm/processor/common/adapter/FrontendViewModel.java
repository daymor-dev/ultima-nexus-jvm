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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedWriteRules;

/**
 * The single neutral resolution of an entity's frontend view surface: the routes
 * the views mount at, the rendering backends selected, and the ordered display
 * and form fields.
 *
 * <p>
 * This is the one authority both the frontend view generator and the frontend
 * test generator derive from, so the emitted views and the tests that exercise
 * them can never disagree about a route, a field's editability, or which backend
 * was produced. Everything here is computed from the entity metadata and its
 * resolved {@link FrontendDirective}; nothing depends on a rendering backend.
 * </p>
 *
 * {@snippet :
 * FrontendViewModel view = FrontendViewModel.of(metadata, FrontendReadOnlyFields.of(sourceType));
 *
 * if (view != null && view.rendersFor(FrontendViewModel.HTMX)) {
 *
 *     String path = view.uiBasePath(); // "/ui/notes"
 * }
 * }
 *
 * @param  route       the list route the views mount at, with no leading slash
 *                     (for example {@code "notes"} or an overridden
 *                     {@code "admin/notes"})
 * @param  fields      the ordered display-and-form fields
 * @param  clientBound whether the views bind to the generated typed client
 *                     rather than the in-process service
 * @param  renderers   the rendering-backend keys selected for this entity, in
 *                     declaration order
 * @param  output      what the multiplatform renderer writes: how data is kept on the device and whether the screens
 *                     are generated over it
 * @param  shape       which fields the list and detail views show, from the
 *                     entity's {@code @ListView} and {@code @DetailView}
 * @param  facets      the filters the list offers, resolved against the filter
 *                     surface the backend serves; empty until attached
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record FrontendViewModel(
    String route, List<FrontendFieldModel> fields, boolean clientBound, Set<String> renderers, ComposeOutput output,
    FrontendViewShape shape, List<ListFacet> facets) {

    /** The URL path segment isolating the htmx UI from the JSON REST API. */
    public static final String UI_PREFIX = "ui";

    /** The Vaadin rendering-backend key. */
    public static final String VAADIN = "vaadin";

    /** The htmx rendering-backend key. */
    public static final String HTMX = "htmx";

    /** The Compose Multiplatform rendering-backend key. */
    public static final String COMPOSE = "compose";

    /**
     * The constraint annotations that make a field mandatory on the write path.
     *
     * <p>
     * Matched by simple name so the neutral model stays free of a validation
     * vendor: the same names are spelled {@code jakarta.validation.constraints}
     * today and were {@code javax.validation.constraints} before it.
     * </p>
     */
    private static final Set<String> REQUIRING_CONSTRAINTS = Set.of("NotNull", "NotBlank", "NotEmpty");

    /**
     * Canonical constructor defensively copying the field list and renderer keys
     * while preserving declaration order.
     *
     * @param route       the list route without a leading slash
     * @param fields      the ordered display-and-form fields
     * @param clientBound whether the views bind to the typed client
     * @param renderers   the selected rendering-backend keys
     * @param output      the multiplatform output: whether the screens read from a local
     *                    store, and whether they are generated
     * @param shape       the declared list, detail and wizard shape
     * @param facets      the filters the list offers
     */
    public FrontendViewModel {

        fields = List.copyOf(fields);
        renderers = Collections.unmodifiableSet(new LinkedHashSet<>(renderers));
        Objects.requireNonNull(shape, "shape");
        facets = List.copyOf(facets);
    }

    /**
     * Creates a view whose list offers no filter yet: the facets are resolved against the backend's filter surface,
     * which the view model alone does not know, and attached with {@link #withFacets(List)}.
     *
     * @param route       the view's route.
     * @param fields      the fields the views show.
     * @param clientBound whether the views call a remote service through its typed client.
     * @param renderers   the renderers the views are generated for.
     * @param offline     whether the multiplatform screens keep a local store.
     * @param shape       the declared list, detail and wizard shape.
     */
    public FrontendViewModel(
        final String route, final List<FrontendFieldModel> fields, final boolean clientBound,
        final Set<String> renderers, final boolean offline, final FrontendViewShape shape) {

        this(route, fields, clientBound, renderers, ComposeOutput.of(offline), shape, List.of());
    }

    /**
     * Returns this view with the filters its list offers.
     *
     * {@snippet :
     *
     * FrontendViewModel filtered = view.withFacets(ListFacets.resolve(view, servable).facets());
     * }
     *
     * @param  resolved the facets, resolved against the backend's filter surface.
     * @return          the view offering them.
     */
    public FrontendViewModel withFacets(final List<ListFacet> resolved) {

        return new FrontendViewModel(route, fields, clientBound, renderers, output, shape, resolved);
    }

    /**
     * Whether the multiplatform screens read from a local store or queue.
     *
     * @return {@code true} unless the screens call the server directly.
     */
    public boolean offline() {

        return output.offline();
    }

    /**
     * Whether the offline repository only queues writes: no pull, no local store and no screens.
     *
     * @return {@code true} for the write-only repository.
     */
    public boolean queueOnly() {

        return output.queueOnly();
    }

    /**
     * Returns whether the given rendering backend is generated for this entity.
     *
     * @param  rendererKey the renderer key, for example {@link #VAADIN}
     * @return             {@code true} when that renderer emits for this entity
     */
    public boolean rendersFor(final String rendererKey) {

        return renderers.contains(rendererKey);
    }

    /**
     * Creates a view model whose views take their default shape.
     *
     * @param  route       the entity's list route.
     * @param  fields      the displayable fields.
     * @param  clientBound whether the views bind to the generated typed client.
     * @param  renderers   the renderer keys the entity emits for.
     * @param  offline     whether the multiplatform screens read from a local
     *                     store.
     * @return             the view model.
     */
    public static FrontendViewModel of(
        final String route, final List<FrontendFieldModel> fields, final boolean clientBound,
        final Set<String> renderers, final boolean offline) {

        return new FrontendViewModel(route, fields, clientBound, renderers, offline, FrontendViewShape.UNSTATED);
    }

    /**
     * Resolves the view model for an entity, or {@code null} when the entity
     * requests no frontend.
     *
     * <p>
     * Read-only fields are supplied explicitly rather than inferred from the
     * property's propagated annotations: the framework's {@code @DtoField}
     * annotation is stripped from the generated entity, so a
     * propagated-annotation scan would miss it. Resolve the set with
     * {@link FrontendReadOnlyFields} from the source type.
     * </p>
     *
     * @param  metadata           the entity metadata
     * @param  readOnlyFieldNames the names of fields that are read-only (present
     *                            on the response, rejected on write), excluded from
     *                            the editable form
     * @return                    the resolved view model, or {@code null} when no
     *                            {@code @GenerateFrontend} is present
     */
    public static FrontendViewModel of(final EntityMetadata metadata, final Set<String> readOnlyFieldNames) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();

        if (directive == null) {

            return null;
        }
        final FrontendViewShape shape = directive.shape();
        final Set<String> renderers = renderersOf(directive);

        // An offline store is only meaningful where the screens can lose their connection, which
        // is the multiplatform renderer's targets. Resolving it against the selected renderers
        // here keeps every consumer from having to re-check the pairing, and stops the model from
        // ever holding "offline" for a frontend that runs beside the server.
        ComposeOutput composeOutput = ComposeOutput.of(false);

        if (renderers.contains(COMPOSE)) {

            composeOutput = new ComposeOutput(directive.offlineMode(), directive.screens());
        }

        return new FrontendViewModel(routeOf(metadata, directive), fieldsOf(metadata, readOnlyFieldNames, shape),
            directive.isClientBound(), renderers, composeOutput, shape, List.of());
    }

    // The in-process renderers emit by default, so an entity that names no backend still gets a
    // UI. Compose is named explicitly instead: its output is Kotlin for another toolchain, so
    // adding it to the default set would change what every existing frontend entity emits.
    private static Set<String> renderersOf(final FrontendDirective directive) {

        final Set<String> selected = new LinkedHashSet<>();

        for (final String key: List.of(VAADIN, HTMX)) {

            if (directive.emitsFor(key)) {

                selected.add(key);
            }
        }

        if (directive.backends().contains(COMPOSE)) {

            selected.add(COMPOSE);
        }
        return selected;
    }

    /**
     * Returns the htmx UI base path — the derived route under the {@code /ui/}
     * prefix (for example {@code "/ui/notes"}).
     *
     * @return the htmx base path with a leading slash
     */
    public String uiBasePath() {

        return "/" + UI_PREFIX + "/" + route;
    }

    /**
     * Returns the Vaadin form-view route (the list route with a
     * {@code "/form"} suffix).
     *
     * @return the form route without a leading slash
     */
    public String formRoute() {

        return route + "/form";
    }

    /**
     * Returns the Vaadin history-timeline route — the list route with an
     * entity-id parameter and a {@code "/history"} suffix (for example
     * {@code "orders/:id/history"}).
     *
     * @return the history route without a leading slash
     */
    public String historyRoute() {

        return route + "/:id/history";
    }

    /**
     * Returns the human-readable navigation title derived from the list route
     * (for example {@code "blog-posts"} becomes {@code "Blog Posts"}).
     *
     * <p>
     * Both backends read this: the Vaadin list view carries it as its
     * {@code @Menu} title so the drawer entry is readable, and the htmx nav and
     * index link to it under the same label — one source of truth for the name a
     * user sees.
     * </p>
     *
     * @return the title-cased navigation label
     */
    public String menuTitle() {

        return menuTitleOf(route);
    }

    /**
     * Derives the title-cased navigation label of a frontend route.
     *
     * <p>
     * Shared so a declared dashboard page heads an embedded entity's section with
     * the same label the navigation and that entity's own view already use.
     * </p>
     *
     * @param  route the list route with no leading slash
     * @return       the title-cased navigation label
     */
    public static String menuTitleOf(final String route) {

        final String lastSegment = route.substring(route.lastIndexOf('/') + 1);
        final StringBuilder title = new StringBuilder(lastSegment.length() + 4);

        for (final String word: lastSegment.split("-")) {

            if (!word.isEmpty()) {

                if (!title.isEmpty()) {

                    title.append(' ');
                }
                title.append(NamingConventions.capitalize(word));
            }
        }
        return title.toString();
    }

    /**
     * The fields the list view shows, in the order the entity declared them.
     *
     * @return the list's columns, every displayable field when unstated.
     */
    public List<FrontendFieldModel> columnFields() {

        if (shape.columns().isEmpty()) {

            return fields;
        }

        return named(shape.columns());
    }

    /**
     * The fields the detail view shows, in the order the entity declared them.
     *
     * @return the detail rows, every displayable field when unstated.
     */
    public List<FrontendFieldModel> detailFields() {

        if (shape.detail().isEmpty()) {

            return fields;
        }

        return named(shape.detail());
    }

    private List<FrontendFieldModel> named(final List<String> names) {

        final List<FrontendFieldModel> selected = new ArrayList<>(names.size());

        for (final String name: names) {

            for (final FrontendFieldModel field: fields) {

                if (field.name().equals(name)) {

                    selected.add(field);
                }
            }
        }
        return List.copyOf(selected);
    }

    /**
     * The form's steps, each resolved to the editable fields it collects.
     *
     * <p>
     * An editable field the entity left out of every declared step is appended
     * in a final step of its own, so adding a field to an entity that already
     * declares a wizard can never make it unreachable. An entity that declares
     * no wizard resolves to a single unnamed step holding every editable field,
     * which is what lets a renderer treat the one-page and multi-step forms
     * through the same code.
     * </p>
     *
     * @return the ordered steps, never empty.
     */
    public List<FrontendStep> formSteps() {

        final List<FrontendFieldModel> editable = editableFields();

        if (shape.steps().isEmpty()) {

            return List.of(new FrontendStep("", namesOf(editable)));
        }
        final Set<String> editableNames = new LinkedHashSet<>(namesOf(editable));
        final List<FrontendStep> resolved = new ArrayList<>(shape.steps().size() + 1);
        final Set<String> grouped = new LinkedHashSet<>();

        for (final FrontendStep step: shape.steps()) {

            resolved.add(resolve(step, editableNames, grouped));
        }
        final List<String> ungrouped = new ArrayList<>();

        for (final String name: editableNames) {

            if (!grouped.contains(name)) {

                ungrouped.add(name);
            }
        }

        if (!ungrouped.isEmpty()) {

            resolved.add(new FrontendStep("", ungrouped));
        }

        return List.copyOf(resolved);
    }

    // A field the step names but the form cannot write is dropped rather than emitted: the
    // compiler already reports it, and a renderer must not be handed a field it cannot bind.
    private static
        FrontendStep resolve(final FrontendStep step, final Set<String> editableNames, final Set<String> grouped) {

        final List<String> collected = new ArrayList<>(step.fields().size());

        for (final String field: step.fields()) {

            if (editableNames.contains(field)) {

                collected.add(field);
                grouped.add(field);
            }
        }

        return new FrontendStep(step.title(), collected);
    }

    private static List<String> namesOf(final List<FrontendFieldModel> models) {

        final List<String> names = new ArrayList<>(models.size());

        for (final FrontendFieldModel model: models) {

            names.add(model.name());
        }
        return names;
    }

    /**
     * Returns the editable form fields, in declaration order.
     *
     * @return the editable fields; the identifier and read-only fields are
     *         excluded
     */
    public List<FrontendFieldModel> editableFields() {

        final List<FrontendFieldModel> editable = new ArrayList<>(fields.size());

        for (final FrontendFieldModel field: fields) {

            if (field.editable()) {

                editable.add(field);
            }
        }
        return List.copyOf(editable);
    }

    private static String routeOf(final EntityMetadata metadata, final FrontendDirective directive) {

        return routeOf(metadata.entitySimpleName(), directive);
    }

    /**
     * Resolves an entity's frontend list route — the directive's explicit route
     * when it names one, otherwise the pluralised kebab-case entity name.
     *
     * <p>
     * Shared so a declared dashboard page links an embedded entity's section to
     * the route that entity's own views are actually mounted at, without building
     * that entity's full metadata.
     * </p>
     *
     * @param  entitySimpleName the entity's simple name
     * @param  directive        the entity's frontend directive, or {@code null}
     *                          when it declares none
     * @return                  the list route with no leading slash
     */
    public static String routeOf(final String entitySimpleName, final @Nullable FrontendDirective directive) {

        if (directive == null || directive.route().isEmpty()) {

            return NamingConventions.pluralize(NamingConventions.toKebabCase(entitySimpleName));
        }
        return directive.route();
    }

    // Ordering by the declared columns rather than filtering to them keeps every field available to
    // the form, which must still write a field the list does not show.
    private static List<FrontendFieldModel> fieldsOf(
        final EntityMetadata metadata, final Set<String> readOnlyFields, final FrontendViewShape shape) {

        final List<FrontendFieldModel> fields = new ArrayList<>();
        final TypeName idType = metadata.idType();
        final Set<String> sortable = new LinkedHashSet<>(shape.sortable());
        final Set<String> filterable = new LinkedHashSet<>(shape.filterable());
        final Set<String> writeRestricted = new LinkedHashSet<>();

        for (final RestrictedWriteRules.Rule rule: RestrictedWriteRules.of(metadata)) {

            writeRestricted.add(rule.field());
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (isDisplayable(property)) {

                fields.add(fieldModelOf(property, idType, readOnlyFields, sortable, filterable,
                    writeRestricted.contains(property.fieldName()), declarationOf(metadata, property.fieldName())));
            }
        }
        return ordered(fields, shape.columns());
    }

    private static List<FrontendFieldModel> ordered(final List<FrontendFieldModel> fields, final List<String> columns) {

        if (columns.isEmpty()) {

            return List.copyOf(fields);
        }
        final List<FrontendFieldModel> reordered = new ArrayList<>(fields.size());

        for (final String column: columns) {

            for (final FrontendFieldModel field: fields) {

                if (field.name().equals(column)) {

                    reordered.add(field);
                }
            }
        }

        for (final FrontendFieldModel field: fields) {

            if (!columns.contains(field.name())) {

                reordered.add(field);
            }
        }
        return List.copyOf(reordered);
    }

    // A relationship IS displayable. It was excluded outright here, which is the single reason no
    // declared relationship ever reached a generated form: the field never entered the view model, so
    // nothing downstream could render it. Embeddables stay out -- they are a shape, not a link, and a
    // form renders their components rather than the value itself.
    private static boolean isDisplayable(final PropertyDescriptor property) {

        return !property.isEmbeddable() && !property.isAutoEmbeddable();
    }

    // A to-many link is displayable but NOT editable through the form: the request body carries no
    // collection component at all -- a relationship of many is written through the link endpoint, one
    // member at a time. Emitting a form field for it produced a String the form held and a Set<Target>
    // its accessor claimed to return, which does not compile; and had it compiled there was nothing on
    // the request to submit it to. Chips are a second write phase after save, not a body field.
    //
    // A write-restricted field is never "required" here, because that flag is checked for every viewer
    // and this field is one only some viewers may fill in: a viewer without the role would be told to
    // supply a field their form does not show. Whether a create needs it is decided per viewer from the
    // restricted-write rules instead.
    private static FrontendFieldModel fieldModelOf(
        final PropertyDescriptor property, final TypeName idType, final Set<String> readOnlyFields,
        final Set<String> sortable, final Set<String> filterable, final boolean writeRestricted,
        final UiFieldDeclaration declared) {

        final boolean identifier = property.type().equals(idType) || property.type().box().equals(idType.box());
        final String name = property.fieldName();
        final FieldLink link = FieldLink.of(property);
        final boolean editable = !identifier && !readOnlyFields.contains(name) && !link.toMany();
        final String label = declared.labelOr(labelOf(name));
        return new FrontendFieldModel(name, label, property.type(), property.isEnum(), editable,
            isRequired(property) && !writeRestricted,
            new FieldSurface(new FieldListing(sortable.contains(name), filterable.contains(name)),
                FieldConstraints.of(property), link, declared.presentation()));
    }

    private static UiFieldDeclaration declarationOf(final EntityMetadata metadata, final String field) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();

        if (directive == null) {

            return UiFieldDeclaration.NONE;
        }
        return directive.fieldDeclaration(field);
    }

    /**
     * Returns whether the property must be supplied.
     *
     * <p>
     * Read from the property's own constraints rather than from its nullability: a boxed type is nullable in Java
     * whether or not the API rejects a missing value, so only a declared constraint distinguishes "may be absent"
     * from "must be supplied".
     * </p>
     *
     * @param  property the property.
     * @return          {@code true} when it carries a not-null, not-blank or not-empty constraint.
     */
    public static boolean isRequired(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotation.type instanceof final ClassName name && REQUIRING_CONSTRAINTS.contains(name.simpleName())) {

                return true;
            }
        }
        return false;
    }

    /**
     * Derives a field's human-readable column and input label from its property
     * name, splitting camel case into words.
     *
     * <p>
     * Shared so a declared dashboard page labels an embedded entity's columns
     * exactly as that entity's own list view does, rather than deriving its own
     * labels that could drift from them.
     * </p>
     *
     * @param  fieldName the property name
     * @return           the human-readable label
     */
    public static String labelOf(final String fieldName) {

        final StringBuilder label = new StringBuilder(fieldName.length() + 4);
        label.append(Character.toUpperCase(fieldName.charAt(0)));

        for (int index = 1; index < fieldName.length(); index++) {

            final char current = fieldName.charAt(index);

            if (Character.isUpperCase(current)) {

                label.append(' ');
            }
            label.append(current);
        }
        return label.toString();
    }

    /**
     * A single frontend field: its property name, human-readable label, declared
     * type, and whether it is an editable form input.
     *
     * @param  name     the property name (the accessor and submit key)
     * @param  label    the human-readable column and input label
     * @param  type     the property's declared type, coerced from the
     *                  submitted string on the write path
     * @param  isEnum   whether the declared type is an enum, so the write-path
     *                  coercion parses the submitted name through
     *                  {@code Enum.valueOf} rather than passing the raw string
     * @param  editable whether the field is an editable form input
     * @param  required whether the write path rejects a missing value, so a
     *                  form can say so before it submits rather than after
     * @param  surface  what the views offer on this field — the list's sorting
     *                  and filtering, and the bounds the form holds a value to
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record FrontendFieldModel(
        String name, String label, TypeName type, boolean isEnum, boolean editable, boolean required,
        FieldSurface surface) {

        /**
         * Canonical constructor rejecting an absent surface.
         *
         * @param name     the property name.
         * @param label    the human-readable label.
         * @param type     the property's declared type.
         * @param isEnum   whether the declared type is an enum.
         * @param editable whether the field is an editable form input.
         * @param required whether the write path rejects a missing value.
         * @param surface  what the views offer on this field.
         */
        public FrontendFieldModel {

            Objects.requireNonNull(surface, "surface");
        }

        /**
         * Creates a field the list neither sorts nor filters by.
         *
         * @param  name     the field's name on the model.
         * @param  label    the human-readable label the views show.
         * @param  type     the field's declared type.
         * @param  isEnum   whether the field is an enum.
         * @param  editable whether the form may write the field.
         * @param  required whether a value must be supplied.
         * @return          the field.
         */
        public static FrontendFieldModel of(
            final String name, final String label, final TypeName type, final boolean isEnum, final boolean editable,
            final boolean required) {

            return new FrontendFieldModel(name, label, type, isEnum, editable, required, FieldSurface.NONE);
        }

        /**
         * What the list offers on this field.
         *
         * @return the listing.
         */
        public FieldListing listing() {

            return surface.listing();
        }

        /**
         * The bounds the property's Bean Validation annotations declare.
         *
         * @return the constraints.
         */
        public FieldConstraints constraints() {

            return surface.constraints();
        }

        /**
         * What this field points at, when it points at another entity.
         *
         * @return the link, {@link FieldLink#NONE} for a field holding a value.
         */
        public FieldLink link() {

            return surface.link();
        }

        /**
         * Whether the list offers sorting by this field.
         *
         * @return {@code true} when the entity declared it sortable.
         */
        public boolean sortable() {

            return surface.listing().sortable();
        }

        /**
         * Whether the list offers filtering by this field.
         *
         * @return {@code true} when the entity declared it filterable.
         */
        public boolean filterable() {

            return surface.listing().filterable();
        }

        /**
         * How the field is presented beyond its value: the relationship it is shown with and, on a relationship,
         * the related property naming a row.
         *
         * @return the presentation, {@link FieldPresentation#NONE} for a field declaring none.
         */
        public FieldPresentation presentation() {

            return surface.presentation();
        }
    }

    /**
     * How one field is presented, as {@code @UiField} declares it.
     *
     * @param  shownWith    the to-one relationship the field is shown with, or an empty string when it is always
     *                      shown.
     * @param  optionLabel  on a relationship field, the related entity's property naming one of its rows, or an
     *                      empty string for the row's identifier.
     * @param  contextLabel the label the form shows a conditional field under, naming the chosen related row with
     *                      {@link #CHOSEN_ROW}, or an empty string when the form uses the field's own label. Only the
     *                      form has one chosen row to name; a list column or a detail row keeps the plain label.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record FieldPresentation(String shownWith, String optionLabel, String contextLabel) {

        /** The presentation of a field declaring none. */
        public static final FieldPresentation NONE = new FieldPresentation("", "", "");

        /** The placeholder a conditional field's label names the chosen related row by. */
        public static final String CHOSEN_ROW = "{0}";

        /**
         * Canonical constructor rejecting absent members.
         *
         * @param shownWith    the relationship the field is shown with.
         * @param optionLabel  the related property naming a row.
         * @param contextLabel the form's label naming the chosen row.
         */
        public FieldPresentation {

            Objects.requireNonNull(shownWith, "shownWith");
            Objects.requireNonNull(optionLabel, "optionLabel");
            Objects.requireNonNull(contextLabel, "contextLabel");
        }

        /**
         * Whether the field appears only once a relationship is chosen.
         *
         * @return {@code true} when {@link #shownWith()} names a relationship.
         */
        public boolean conditional() {

            return !shownWith.isEmpty();
        }
    }

    /**
     * What an entity's list view offers on one field.
     *
     * @param  sortable   whether the list may be sorted by the field.
     * @param  filterable whether the list may be filtered by the field.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record FieldListing(boolean sortable, boolean filterable) {

        /** The listing of a field the list neither sorts nor filters by. */
        public static final FieldListing NONE = new FieldListing(false, false);
    }

    /**
     * What the generated views offer on one field, beyond rendering its value.
     *
     * <p>
     * Grouped rather than carried as two more components on the field, because
     * they are one question asked twice: what may a surface DO with this field.
     * The list answers it with sorting and filtering, the form with the bounds it
     * holds a typed value to.
     * </p>
     *
     * @param  listing      what the list offers on the field.
     * @param  constraints  the bounds the form holds a value to, so it applies the
     *                      rule the server will rather than discovering it from a
     *                      rejected request.
     * @param  link         what the field points at, when it points at another entity
     *                      rather than holding a value of its own.
     * @param  presentation how the field is presented beyond its value, as
     *                      {@code @UiField} declares it.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record FieldSurface(
        FieldListing listing, FieldConstraints constraints, FieldLink link, FieldPresentation presentation) {

        /** The surface of a field that is merely rendered. */
        public static final FieldSurface NONE
            = new FieldSurface(FieldListing.NONE, FieldConstraints.none(), FieldLink.NONE);

        /**
         * Canonical constructor rejecting absent parts.
         *
         * @param listing      what the list offers.
         * @param constraints  the declared bounds.
         * @param link         what the field points at, when it points at another entity.
         * @param presentation how the field is presented beyond its value.
         */
        public FieldSurface {

            Objects.requireNonNull(listing, "listing");
            Objects.requireNonNull(constraints, "constraints");
            Objects.requireNonNull(link, "link");
            Objects.requireNonNull(presentation, "presentation");
        }

        /**
         * Creates a surface for a field declaring no presentation.
         *
         * @param listing     what the list offers.
         * @param constraints the declared bounds.
         * @param link        what the field points at, when it points at another entity.
         */
        public FieldSurface(final FieldListing listing, final FieldConstraints constraints, final FieldLink link) {

            this(listing, constraints, link, FieldPresentation.NONE);
        }

        /**
         * Creates a surface for a field that points at nothing.
         *
         * @param  listing     what the list offers.
         * @param  constraints the declared bounds.
         * @return             the surface.
         */
        public static FieldSurface of(final FieldListing listing, final FieldConstraints constraints) {

            return new FieldSurface(listing, constraints, FieldLink.NONE);
        }
    }
}
