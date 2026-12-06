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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Emits the per-entity htmx controller — the server-rendered CRUD surface of the
 * generated frontend.
 *
 * <p>
 * For an entity carrying {@code @GenerateFrontend} with the htmx backend, this
 * generator produces a {@code {Entity}HtmxController} whose handlers map the full
 * CRUD surface over the shared htmx fragments: a list, a create form and its
 * submit, an edit form loaded from an identifier and its update, and a delete.
 * Each handler stays thin — it maps the route, builds the neutral view model
 * through {@code HtmxViewSupport}, assembles the typed request through the shared
 * {@link FrontendBinding}, and returns a redirect — so the fragment templates own
 * the rendering and the write ports own the persistence.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile controller = new FrontendHtmxControllerGenerator(metadata, "proc.Name", binding, view,
 *     new FrontendHtmxLinks(export, false, null), false).generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// One private emitter method per generated CRUD handler plus their shared builders — the method count is the
// size of the controller's route surface, not a decomposition smell.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects", "checkstyle:ParameterNumber"
})
final class FrontendHtmxControllerGenerator {

    /** Subpackage the generated frontend glue is emitted into. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** Suffix of the generated htmx controller class. */
    private static final String CONTROLLER_SUFFIX = "HtmxController";

    /** Suffix of the shared data-accessor class. */
    private static final String DATA_ACCESSOR_SUFFIX = "FrontendDataAccessor";

    /** Suffix of the generated filter accessor. */
    private static final String FILTER_ACCESSOR_SUFFIX = "FrontendFilterAccessor";

    /** The filter-accessor field and constructor parameter. */
    private static final String FILTERS_FIELD = "filters";

    /** The query-parameter map a filtered list reads its selection from. */
    private static final String QUERY = "query";

    /** The local holding what the list is narrowed to. */
    private static final String SELECTION = "selection";

    /** The local accessor answering with the rows the selection leaves. */
    private static final String ROWS_LOCAL = "rows";

    /** {@code @Generated} value member name. */
    private static final String VALUE = "value";

    /** The data-accessor field name. */
    private static final String ACCESSOR_FIELD = "accessor";

    /** The write-delegate field name, shared with {@link FrontendBinding}. */
    private static final String DATA_FIELD = FrontendBinding.DELEGATE_FIELD;

    /** The htmx navigation-registry constructor parameter name. */
    private static final String NAV_REGISTRY_PARAM = "navRegistry";

    /** The text-resolver constructor parameter and field name. */
    private static final String TEXT_RESOLVER_FIELD = "textResolver";

    /** Spring model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The route path of the create form and, with an id, the edit form. */
    private static final String FORM_PATH = "/form";

    /** The route path carrying an entity identifier. */
    private static final String ID_PATH = "/{id}";

    /** {@code $T.of(} immutable-list open template. */
    private static final String LIST_OPEN = "$T.of(";

    /** {@code return $S} statement template. */
    private static final String RETURN_LITERAL = "return $S";

    /** Redirect-response prefix. */
    private static final String REDIRECT = "redirect:";

    /** Statement returning the shared form view name. */
    private static final String RETURN_FORM_VIEW = "return $T.FORM_VIEW";

    /** The change-feed path segment appended to the entity's REST base. */
    private static final String STREAM_SEGMENT = "/stream";

    /** The local holding the viewer a list is rendered for. */
    private static final String VIEWER = "viewer";

    /** Statement resolving the viewer once per list rendering. */
    private static final String VIEWER_LOCAL = "final $T viewer = $N.currentViewer()";

    /** Statement adding a new-row form's sharing choice to the model. */
    private static final String NEW_ROW_SHARING = "model.addAllAttributes($T.newRowSharing($N, $N.currentViewer()))";

    /** Statement adding a stored-row form's sharing choice to the model. */
    private static final String STORED_ROW_SHARING
        = "model.addAllAttributes($T.storedRowSharing($N, $N.currentViewer(), $L))";

    /** The local holding the row an edit form loads. */
    private static final String EXISTING = "existing";

    /** The local holding the row an update replaces. */
    private static final String STORED = "stored";

    /** The submitted sharing-choice parameter. */
    private static final String SHARING_CHOICE = "sharingChoice";

    /** The local holding the owner an owned write carries. */
    private static final String DECIDED_OWNER = "decidedOwner";

    /** The stored owner a create passes, having no stored row. */
    private static final CodeBlock NULL_LITERAL = CodeBlock.of("null");

    /** The write kind a create handler checks its submission as. */
    private static final CodeBlock CREATE_KIND = CodeBlock.of("$T.CREATE", RestrictedWriteClassNames.WRITE_KIND);

    /** The write kind an update handler checks its submission as. */
    private static final CodeBlock REPLACE_KIND = CodeBlock.of("$T.REPLACE", RestrictedWriteClassNames.WRITE_KIND);

    /** The {@code @RequestParam} member saying whether the parameter must be present. */
    private static final String REQUIRED_MEMBER = "required";

    /** The lambda parameter naming the restricted field a submission is read for. */
    private static final String SUBMITTED_FIELD = "restrictedField";

    /** Field-assignment statement template ({@code this.field = field}). */
    private static final String ASSIGN = "this.$N = $N";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The data-binding resolver (service vs client). */
    private final FrontendBinding binding;

    /** The neutral view model — routes and fields shared with the view generator. */
    private final FrontendViewModel view;

    /** What the generated list links to beside its own routes. */
    private final FrontendHtmxLinks links;

    /** What the entity's row ownership adds to the controller. */
    private final FrontendOwnershipEmission ownership;

    /** What the entity's write-restricted fields add to the controller. */
    private final FrontendRestrictedWritesEmission restricted;

    /** The to-one relationships the form lets the viewer choose. */
    private final FrontendPickers pickers;

    /** Whether the edit page loads the uploads of the entity's attachments. */
    private final boolean offersUploads;

    /** The ordered-children editors the edit page loads. */
    private final List<FrontendChildrenEditors.Editor> editors;

    /**
     * Creates an htmx-controller generator for one entity.
     *
     * @param metadata      the entity metadata
     * @param processorName the originating processor name
     * @param binding       the data-binding resolver
     * @param view          the neutral view model
     * @param links         what the generated list links to beside its own routes:
     *                      the declared downloads, the change feed, the rendition
     *                      set its rows lead with
     * @param offersUploads whether the edit page loads the uploads of the entity's
     *                      attachments, which a controller of their own serves
     * @param pickers       the to-one relationships the form lets the viewer choose
     * @param editors       the ordered-children editors the edit page loads, which a controller of their own serves
     */
    FrontendHtmxControllerGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final FrontendViewModel view, final FrontendHtmxLinks links, final boolean offersUploads,
        final FrontendPickers pickers, final List<FrontendChildrenEditors.Editor> editors) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.binding = binding;
        this.view = view;
        this.links = links;
        this.ownership = new FrontendOwnershipEmission(metadata, binding, view);
        this.restricted = new FrontendRestrictedWritesEmission(metadata);
        this.pickers = pickers;
        this.offersUploads = offersUploads;
        this.editors = editors;
    }

    /**
     * Generates the htmx controller file.
     *
     * @return the generated controller file
     */
    JavaFile generate() {

        final ClassName accessorType = frontendType(DATA_ACCESSOR_SUFFIX);

        final TypeSpec.Builder type = TypeSpec.classBuilder(metadata.entitySimpleName() + CONTROLLER_SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.HTMX_VIEW)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", view.uiBasePath())
                .build())
            .addField(accessorType, ACCESSOR_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(FrontendClassNames.UI_TEXT_RESOLVER, TEXT_RESOLVER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(binding.delegateType(), DATA_FIELD, Modifier.PRIVATE, Modifier.FINAL);

        if (filtered()) {

            type.addField(frontendType(FILTER_ACCESSOR_SUFFIX), FILTERS_FIELD, Modifier.PRIVATE, Modifier.FINAL);
        }

        if (linksToApi()) {

            type.addField(FrontendApiPrefix.field());
        }

        if (links.thumbnails().applies()) {

            type.addField(links.thumbnails().field());
        }

        if (ownership.applies()) {

            type.addField(ownership.ruleField());
        }

        if (restricted.applies()) {

            type.addField(restricted.ruleField());
        }

        if (needsViewer()) {

            type.addField(FrontendClassNames.UI_VIEWER_SOURCE, FrontendOwnershipEmission.VIEWERS, Modifier.PRIVATE,
                Modifier.FINAL);
        }

        if (pickers.applies()) {

            type.addField(pickers.accessorType(), FrontendPickers.PARAM, Modifier.PRIVATE, Modifier.FINAL);
        }
        type.addMethod(constructor(accessorType))
            .addMethod(list())
            .addMethod(newForm())
            .addMethod(editForm())
            .addMethod(create())
            .addMethod(update())
            .addMethod(delete());
        type.addMethods(new FrontendHtmxFormFragments(pickers, ownership.inputFields(view.fields()), fields(),
            view.uiBasePath(), method -> addRestrictedFormAttributes(method, REPLACE_KIND)).methods());

        return JavaFile.builder(metadata.packageName() + FRONTEND_SUBPACKAGE, type.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec constructor(final ClassName accessorType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(accessorType, ACCESSOR_FIELD, Modifier.FINAL)
            .addParameter(FrontendClassNames.HTMX_NAV_REGISTRY, NAV_REGISTRY_PARAM, Modifier.FINAL)
            .addParameter(FrontendClassNames.UI_TEXT_RESOLVER, TEXT_RESOLVER_FIELD, Modifier.FINAL);

        if (linksToApi()) {

            constructor.addParameter(FrontendApiPrefix.parameter());
        }

        if (needsViewer()) {

            ownership.addViewerParameter(constructor);
            constructor.addStatement(ASSIGN, FrontendOwnershipEmission.VIEWERS, FrontendOwnershipEmission.VIEWERS);
        }

        if (filtered()) {

            constructor.addParameter(frontendType(FILTER_ACCESSOR_SUFFIX), FILTERS_FIELD, Modifier.FINAL)
                .addStatement(ASSIGN, FILTERS_FIELD, FILTERS_FIELD);
        }

        if (pickers.applies()) {

            constructor.addParameter(pickers.accessorType(), FrontendPickers.PARAM, Modifier.FINAL)
                .addStatement(ASSIGN, FrontendPickers.PARAM, FrontendPickers.PARAM);
        }
        constructor.addStatement(ASSIGN, ACCESSOR_FIELD, ACCESSOR_FIELD);
        constructor.addStatement(ASSIGN, TEXT_RESOLVER_FIELD, TEXT_RESOLVER_FIELD);
        binding.bindDelegate(constructor);

        if (linksToApi()) {

            constructor.addStatement(ASSIGN, FrontendApiPrefix.NAME, FrontendApiPrefix.NAME);
        }
        constructor.addStatement("$N.register($S, $S)", NAV_REGISTRY_PARAM, view.menuTitle(), view.uiBasePath());
        return constructor.build();
    }

    private MethodSpec list() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("list")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(FrontendClassNames.GET_MAPPING)
            .returns(String.class)
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL);

        final String rows = narrowRows(method);
        final CodeBlock listArguments
            = CodeBlock.of("$T.listModel($L, $S, $N, $L, $L, $L", FrontendClassNames.HTMX_VIEW_SUPPORT, title(),
                view.uiBasePath(), rows, columns(), exportActions(), liveStreamPath());
        final CodeBlock listModel;

        if (ownership.applies()) {

            method.addStatement(VIEWER_LOCAL, FrontendClassNames.UI_VIEWER, FrontendOwnershipEmission.VIEWERS);
            listModel = CodeBlock.of("$L, row -> $N.canWrite($N, $L))", listArguments,
                FrontendOwnershipEmission.CONSTANT, VIEWER, ownership.ownerOf(CodeBlock.of("row")));
        } else {

            listModel = CodeBlock.of("$L)", listArguments);
        }
        method.addStatement("model.addAllAttributes($L)", withThumbnails(listModel));

        if (filtered()) {

            method.addStatement("model.addAllAttributes($T.model($N.facets($N), $N, $S, $N, $N.findAll().size()))",
                FrontendClassNames.HTMX_LIST_FILTERS, FILTERS_FIELD, SELECTION, SELECTION, view.uiBasePath(), QUERY,
                rows);
        }
        return method.addStatement("return $T.LIST_VIEW", FrontendClassNames.HTMX_VIEW_SUPPORT).build();
    }

    // The list reads the rows its selection leaves: the query parameters name the chosen values, so every filtered
    // list is a link that can be shared and reloaded.
    private String narrowRows(final MethodSpec.Builder method) {

        if (!filtered()) {

            return ACCESSOR_FIELD;
        }
        final List<String> keys = view.facets().stream().map(facet -> facet.field().name()).toList();
        method.addParameter(ParameterSpec.builder(FrontendClassNames.STRING_MULTI_VALUE_MAP, QUERY, Modifier.FINAL)
            .addAnnotation(FrontendClassNames.REQUEST_PARAM)
            .build());
        method.addStatement("final $T $N = $T.selectionOf($N, $T.of($L))", FrontendClassNames.FRONTEND_LIST_FILTER,
            SELECTION, FrontendClassNames.HTMX_LIST_FILTERS, QUERY, FrontendClassNames.LIST,
            CodeBlock.join(keys.stream().map(key -> CodeBlock.of("$S", key)).toList(), ", "));
        method.addStatement("final $T<$T, $T> $N = $T.narrowed($N, $N.findAllMatching($N))",
            FrontendClassNames.FRONTEND_DATA_ACCESSOR, binding.modelType(), metadata.boxedIdType(), ROWS_LOCAL,
            FrontendClassNames.HTMX_LIST_FILTERS, ACCESSOR_FIELD, FILTERS_FIELD, SELECTION);
        return ROWS_LOCAL;
    }

    private boolean filtered() {

        return !view.facets().isEmpty();
    }

    // Each row leads with its record's picture, read under the API prefix where the rendition read is
    // mounted; a row with no label describes its picture by the entity's own translated name.
    private CodeBlock withThumbnails(final CodeBlock listModel) {

        if (!links.thumbnails().applies()) {

            return listModel;
        }
        return CodeBlock.of("$T.withThumbnails($L, $N, $L, $L)", FrontendClassNames.HTMX_THUMBNAIL, listModel,
            FrontendThumbnails.CONSTANT, FrontendApiPrefix.resource(metadata.restPath()), title());
    }

    // The prefix is held only by a controller that links to an endpoint: an unused field would be one
    // more thing a hand-written subclass has to pass for nothing.
    private boolean linksToApi() {

        return links.live() || links.exports() || links.thumbnails().applies();
    }

    private CodeBlock liveStreamPath() {

        if (links.live()) {

            return FrontendApiPrefix.resource(metadata.restPath() + STREAM_SEGMENT);
        }
        return CodeBlock.of("$S", "");
    }

    /**
     * Renders the export downloads the list view offers, or an empty list
     * when the entity declares no {@code @Export}.
     *
     * <p>
     * The controls point at the entity's REST base under the API prefix rather
     * than its UI base, because a download is served by the generated export
     * endpoint, not by a view route.
     * </p>
     *
     * @return the neutral export actions as a code literal.
     */
    private CodeBlock exportActions() {

        return FrontendExportActions.literal(links.exportConfig(), metadata.restPath());
    }

    private MethodSpec newForm() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("newForm")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(getMapping(FORM_PATH))
            .returns(String.class)
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL)
            .addStatement("model.addAllAttributes($T.formModel($L, $S, $S, $L, null))",
                FrontendClassNames.HTMX_VIEW_SUPPORT, title(), view.uiBasePath(), view.uiBasePath(), fields());

        if (ownership.applies()) {

            method.addStatement(NEW_ROW_SHARING, FrontendClassNames.HTMX_OWNERSHIP, FrontendOwnershipEmission.CONSTANT,
                FrontendOwnershipEmission.VIEWERS);
        }
        addRestrictedFormAttributes(method, CREATE_KIND);
        return method.addStatement(RETURN_FORM_VIEW, FrontendClassNames.HTMX_VIEW_SUPPORT).build();
    }

    private MethodSpec editForm() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("editForm")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(getMapping(FORM_PATH + ID_PATH))
            .returns(String.class)
            .addParameter(pathIdParameter())
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL)
            .addStatement("final $T existing = $N.findById(id)", binding.modelType(), ACCESSOR_FIELD)
            .addStatement("model.addAllAttributes($T.formModel($L, $S, $S + \"/\" + id, $L, existing))",
                FrontendClassNames.HTMX_VIEW_SUPPORT, title(), view.uiBasePath(), view.uiBasePath(), fields());

        if (ownership.applies()) {

            method.addStatement(STORED_ROW_SHARING, FrontendClassNames.HTMX_OWNERSHIP,
                FrontendOwnershipEmission.CONSTANT, FrontendOwnershipEmission.VIEWERS, storedOwner(EXISTING));
        }
        addRestrictedFormAttributes(method, REPLACE_KIND);

        if (offersUploads) {

            method.addStatement("model.addAttribute($S, $S + id + $S)", "unAttachmentsPath", view.uiBasePath() + "/",
                FrontendHtmxAttachments.SEGMENT);
        }

        if (!editors.isEmpty()) {

            final List<CodeBlock> paths = new ArrayList<>();

            for (final FrontendChildrenEditors.Editor editor: editors) {

                paths.add(CodeBlock.of("$S + id + $S", view.uiBasePath() + "/",
                    FrontendHtmxChildren.pathOf(editor.collection())));
            }
            method.addStatement("model.addAttribute($S, $T.of($L))", "unChildrenPaths", FrontendClassNames.LIST,
                CodeBlock.join(paths, ", "));
        }
        return method.addStatement(RETURN_FORM_VIEW, FrontendClassNames.HTMX_VIEW_SUPPORT).build();
    }

    private CodeBlock storedOwner(final String row) {

        return CodeBlock.of("$N == null ? null : $L", row, ownership.ownerOf(CodeBlock.of("$N", row)));
    }

    private MethodSpec create() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("create")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(FrontendClassNames.POST_MAPPING)
            .returns(String.class);

        final WriteFields write = writeFields(method, NULL_LITERAL);
        addRestrictedEnforcement(method, CREATE_KIND);
        method.addStatement("$L", binding.saveCall(binding.assembleBody(write.names(), write.values())));
        method.addStatement(RETURN_LITERAL, REDIRECT + view.uiBasePath());
        return method.build();
    }

    private MethodSpec update() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("update")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.POST_MAPPING).addMember(VALUE, "$S", ID_PATH).build())
            .returns(String.class)
            .addParameter(pathIdParameter());

        CodeBlock storedOwner = NULL_LITERAL;

        if (ownership.applies()) {

            method.addStatement("final $T $N = $N.findById(id)", binding.modelType(), STORED, ACCESSOR_FIELD);
            storedOwner = storedOwner(STORED);
        }
        final WriteFields write = writeFields(method, storedOwner);
        addRestrictedEnforcement(method, REPLACE_KIND);
        final CodeBlock id = CodeBlock.of("id");
        method.addStatement("$L",
            binding.updateCall(id, binding.assembleUpdateBody(id, write.names(), write.values())));
        method.addStatement(RETURN_LITERAL, REDIRECT + view.uiBasePath());
        return method.build();
    }

    private MethodSpec delete() {

        return MethodSpec.methodBuilder("delete")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.DELETE_MAPPING).addMember(VALUE, "$S", ID_PATH).build())
            .returns(String.class)
            .addParameter(pathIdParameter())
            .addStatement("$N.deleteById(id)", ACCESSOR_FIELD)
            .addStatement(RETURN_LITERAL, REDIRECT + view.uiBasePath())
            .build();
    }

    private WriteFields writeFields(final MethodSpec.Builder method, final CodeBlock storedOwner) {

        final List<String> names = new ArrayList<>();
        final List<CodeBlock> values = new ArrayList<>();

        for (final FrontendFieldModel field: ownership.inputFields(view.fields())) {

            if (field.editable()) {

                method.addParameter(paramFor(field));
                names.add(field.name());
                // A relationship arrives as the identifier of the chosen row and leaves as that row, looked up among
                // the rows
                // the viewer may read.
                values.add(pickers.writeValue(field, CodeBlock.of("$L", field.name()), restricted,
                    relation -> CodeBlock.of("$L", relation)));
            }
        }

        if (ownership.applies()) {

            addDecidedOwner(method, storedOwner);
            names.add(ownership.ownerName());
            values.add(ownership.ownerValue(CodeBlock.of("$N", DECIDED_OWNER)));
        }
        return new WriteFields(names, values);
    }

    // The owner is decided here from the sharing choice and the stored row, never read from the request:
    // nothing the browser sends can name an owner.
    private void addDecidedOwner(final MethodSpec.Builder method, final CodeBlock storedOwner) {

        method.addParameter(ParameterSpec.builder(ClassName.get(String.class), SHARING_CHOICE, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.REQUEST_PARAM)
                .addMember(VALUE, "$T.SHARING_PARAM", FrontendClassNames.HTMX_OWNERSHIP)
                .addMember(REQUIRED_MEMBER, "$L", false)
                .build())
            .addAnnotation(FrontendClassNames.NULLABLE)
            .build());
        method.addStatement("final $T $N = $N.ownerToSubmit($N.currentViewer(), $T.fromParameter($N), $L)",
            ClassName.get(String.class), DECIDED_OWNER, FrontendOwnershipEmission.CONSTANT,
            FrontendOwnershipEmission.VIEWERS, FrontendClassNames.UI_SHARING, SHARING_CHOICE, storedOwner);
    }

    // The declared label is the argument, not the answer: it is passed as the fallback so an
    // application that translates nothing renders exactly what its annotations said.
    private CodeBlock columns() {

        return CodeBlock.of("$T.columns($N, $S, $L)", FrontendClassNames.HTMX_ENTITY_TEXT, TEXT_RESOLVER_FIELD,
            metadata.entitySimpleName(), elements(FrontendClassNames.HTMX_COLUMN, false, view.columnFields()));
    }

    private CodeBlock fields() {

        return CodeBlock.of("$T.fields($N, $S, $L)", FrontendClassNames.HTMX_ENTITY_TEXT, TEXT_RESOLVER_FIELD,
            metadata.entitySimpleName(),
            elements(FrontendClassNames.HTMX_FIELD, true, ownership.inputFields(view.fields())));
    }

    private CodeBlock title() {

        return CodeBlock.of("$T.entity($N, $S, $S)", FrontendClassNames.HTMX_ENTITY_TEXT, TEXT_RESOLVER_FIELD,
            metadata.entitySimpleName(), metadata.entitySimpleName());
    }

    private CodeBlock elements(
        final ClassName elementType, final boolean withEditable, final List<FrontendFieldModel> selected) {

        final List<CodeBlock> elements = new ArrayList<>();

        for (final FrontendFieldModel field: selected) {

            elements.add(element(elementType, withEditable, field));
        }
        return CodeBlock.of(LIST_OPEN + "$L)", FrontendClassNames.LIST, CodeBlock.join(elements, ", "));
    }

    private CodeBlock element(final ClassName elementType, final boolean withEditable, final FrontendFieldModel field) {

        final ClassName model = binding.modelType();
        final String accessor = binding.accessor(field.name(), field.type());

        if (withEditable && FrontendPickers.picks(field)) {

            return pickers.htmxField(field, model, accessor);
        }

        if (withEditable) {

            return FrontendConditionalFields.gated(field, CodeBlock.of("new $T<>($S, $S, $L, $T::$L)", elementType,
                field.name(), field.label(), field.editable(), model, accessor));
        }
        return CodeBlock.of("new $T<>($S, $S, $T::$L)", elementType, field.name(), field.label(), model, accessor);
    }

    private AnnotationSpec getMapping(final String path) {

        return AnnotationSpec.builder(FrontendClassNames.GET_MAPPING).addMember(VALUE, "$S", path).build();
    }

    private ParameterSpec pathIdParameter() {

        return ParameterSpec.builder(metadata.boxedIdType(), "id", Modifier.FINAL)
            .addAnnotation(FrontendClassNames.PATH_VARIABLE)
            .build();
    }

    // A restricted field's input is not rendered for a viewer who may not write it, nor a masked one
    // on an edit, so the browser sends no such parameter; requiring it would answer that viewer's every save with a
    // 400. A relationship
    // is optional for the same reason: choosing nothing submits an empty value, or none.
    private ParameterSpec paramFor(final FrontendFieldModel field) {

        if (restricted.checks(field.name()) || FrontendPickers.picks(field) || field.presentation().conditional()) {

            return ParameterSpec.builder(ClassName.get(String.class), field.name(), Modifier.FINAL)
                .addAnnotation(AnnotationSpec.builder(FrontendClassNames.REQUEST_PARAM)
                    .addMember(VALUE, "$S", field.name())
                    .addMember(REQUIRED_MEMBER, "$L", false)
                    .build())
                .addAnnotation(FrontendClassNames.NULLABLE)
                .build();
        }
        return ParameterSpec.builder(ClassName.get(String.class), field.name(), Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.REQUEST_PARAM).addMember(VALUE, "$S", field.name()).build())
            .build();
    }

    private boolean needsViewer() {

        return ownership.applies() || restricted.applies();
    }

    private void addRestrictedFormAttributes(final MethodSpec.Builder method, final CodeBlock kind) {

        if (restricted.applies()) {

            method.addStatement("model.addAllAttributes($T.formAttributes($N, $N.currentViewer(), $L))",
                FrontendClassNames.HTMX_RESTRICTED_WRITES, FrontendRestrictedWritesEmission.CONSTANT,
                FrontendOwnershipEmission.VIEWERS, kind);
        }
    }

    // Checked here, on the server, before anything is written: hiding an input is a courtesy to the
    // viewer, and a crafted request can still carry the parameter.
    private void addRestrictedEnforcement(final MethodSpec.Builder method, final CodeBlock kind) {

        if (!restricted.applies()) {

            return;
        }
        final List<CodeBlock> cases = new ArrayList<>();

        for (final FrontendFieldModel field: ownership.inputFields(view.fields())) {

            if (field.editable() && restricted.checks(field.name())) {

                cases.add(CodeBlock.of("case $S -> $N;\n", field.name(), field.name()));
            }
        }
        final CodeBlock submitted = CodeBlock.of("$N -> switch ($N) {\n$>$Ldefault -> null;\n$<}", SUBMITTED_FIELD,
            SUBMITTED_FIELD, CodeBlock.join(cases, ""));
        method.addStatement("$T.enforce($N, $N.currentViewer(), $L, $L)", FrontendClassNames.HTMX_RESTRICTED_WRITES,
            FrontendRestrictedWritesEmission.CONSTANT, FrontendOwnershipEmission.VIEWERS, kind, submitted);
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    private ClassName frontendType(final String suffix) {

        return ClassName.get(metadata.packageName() + FRONTEND_SUBPACKAGE, metadata.entitySimpleName() + suffix);
    }

    /**
     * The ordered editable-field write assembly: the field names and their coerced
     * request-parameter expressions, aligned by index.
     *
     * @param names  the editable field names, in declaration order
     * @param values the coerced request-parameter expressions, aligned with names
     */
    private record WriteFields(List<String> names, List<CodeBlock> values) {}
}
