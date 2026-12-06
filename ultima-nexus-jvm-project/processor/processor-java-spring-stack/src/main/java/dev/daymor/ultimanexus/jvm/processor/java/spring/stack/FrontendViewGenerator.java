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

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacets;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits the per-entity frontend glue over the reusable rendering bases.
 *
 * <p>
 * For an entity carrying {@code @GenerateFrontend} this generator produces the
 * thin subclasses the framework's rendering bases need: a
 * {@code {Entity}FrontendDataAccessor} bridging the in-process service to the
 * neutral {@code FrontendDataAccessor} seam, a Vaadin {@code {Entity}ListView} /
 * {@code {Entity}FormView} pair, and an htmx {@code {Entity}HtmxController}. The
 * bases own all the rendering; the generated glue supplies only the columns, the
 * form fields, the write assembly, and the navigation wiring, so the two backends
 * render the same fields from the same neutral plan.
 * </p>
 *
 * {@snippet :
 * List<JavaFile> sink = new ArrayList<>();
 * new FrontendViewGenerator(metadata, "proc.Name", directive, Set.of()).appendTo(sink);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Codegen orchestrator: it necessarily references the neutral seam class-names, the four per-control accessor
// generators, the binding resolver, and the view model — the coupling is the shape of a view-family emitter.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects", "checkstyle:MethodCount"
})
public final class FrontendViewGenerator {

    /** Subpackage the generated frontend glue is emitted into. */
    static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** {@code @Generated} value member name. */
    private static final String VALUE = "value";

    /** The data-accessor field and delegate name. */
    private static final String ACCESSOR_FIELD = "accessor";

    /** The write-delegate field name, shared with {@link FrontendBinding}. */
    private static final String DATA_FIELD = FrontendBinding.DELEGATE_FIELD;

    /** Suffix of the shared data-accessor class. */
    private static final String DATA_ACCESSOR_SUFFIX = "FrontendDataAccessor";

    /** Suffix of the lifecycle-transition accessor class. */
    private static final String TRANSITION_ACCESSOR_SUFFIX = "FrontendTransitionAccessor";

    /** Suffix of the business-action accessor class. */
    private static final String ACTION_ACCESSOR_SUFFIX = "FrontendActionAccessor";

    /** Suffix of the relationship link/unlink accessor class. */
    private static final String RELATIONSHIP_ACCESSOR_SUFFIX = "FrontendRelationshipAccessor";

    /** Suffix of the generated attachment accessor. */
    private static final String ATTACHMENT_ACCESSOR_SUFFIX = "FrontendAttachmentAccessor";

    /** The attachment-accessor constructor parameter name on the form view. */
    private static final String ATTACHMENTS_PARAM = "attachments";

    /** Suffix of the generated filter accessor. */
    private static final String FILTER_ACCESSOR_SUFFIX = "FrontendFilterAccessor";

    /** The filter-accessor constructor parameter name on the list view. */
    private static final String FILTERS_PARAM = "filters";

    /** Suffix of the generated soft-delete trash-and-restore accessor. */
    private static final String RESTORE_ACCESSOR_SUFFIX = "FrontendRestoreAccessor";

    /** The transition-accessor constructor parameter name on the list view. */
    private static final String TRANSITIONS_PARAM = "transitions";

    /** The action-accessor constructor parameter name on the list view. */
    private static final String ACTIONS_PARAM = "actions";

    /** The relationship-accessor constructor parameter name on the list view. */
    private static final String RELATIONSHIPS_PARAM = "relationships";

    /** Vaadin list-view constructor parameter name for the restore accessor. */
    private static final String RESTORE_PARAM = "restore";

    /** Service-bound live constructor parameter name for the in-process change feed. */
    private static final String CHANGE_FEED_PARAM = "changeFeed";

    /** Service-bound live constructor parameter name for the optional tenant-context provider. */
    private static final String TENANT_PROVIDER_PARAM = "tenantContextProvider";

    /** Client-bound live constructor parameter name for the streaming transport. */
    private static final String STREAM_TRANSPORT_PARAM = "streamTransport";

    /** The change-feed path a client-bound live feed connects to, appended to the client base path. */
    private static final String STREAM_PATH_SUFFIX = "/stream";

    /** Suffix of the Vaadin list-view class. */
    private static final String LIST_VIEW_SUFFIX = "ListView";

    /** Suffix of the Vaadin form-view class. */
    private static final String FORM_VIEW_SUFFIX = "FormView";

    /** Generated route-registrar class-name suffix. */
    private static final String ROUTE_REGISTRAR_SUFFIX = "RouteRegistrar";

    /** Spring model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** Adds a widget built from the entity name, an accessor and the route id, to the form. */
    private static final String ADD_WIDGET = "add(new $T<>($S, $N, id -> $L))";

    /** {@code $T.of(} immutable-list open template. */
    private static final String LIST_OPEN = "$T.of(";

    /** Column-spec construction template. */
    private static final String COLUMN_SPEC = "new $T<>($S, $S, $T::$L)";

    /** {@code return $L} statement template. */
    private static final String RETURN_CODE = "return $L";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The neutral frontend directive driving route and backends. */
    private final FrontendDirective directive;

    /** The resolved {@code @Export} configuration driving the download controls. */
    private final ExportConfig exportConfig;

    /** The data-binding resolver (service vs client). */
    private final FrontendBinding binding;

    /** The neutral view model — routes and fields shared with the test generator. */
    private FrontendViewModel view;

    /** The filter surface the backend serves, which the list's filters are resolved against. */
    private QueryConfig servable = QueryConfig.disabled();

    /** Whether the client-bound Vaadin list view renders a lifecycle-transition column. */
    private final boolean rendersTransitions;

    /** Whether the client-bound Vaadin list view renders a business-action column. */
    private final boolean rendersActions;

    /** Whether the client-bound Vaadin list view renders a relationship link/unlink column. */
    private final boolean rendersRelationships;

    /** Whether the Vaadin list view renders a soft-delete trash-and-restore grid. */
    private final boolean rendersRestore;

    /** Whether the list views subscribe to the entity's change feed for live updates. */
    private final boolean rendersLive;

    /** The live-update inputs — stream exposure and, for the client binding, the remote service + base path. */
    private final LiveConfig liveConfig;

    /** What the entity's row ownership adds to the views. */
    private final FrontendOwnershipEmission ownership;

    /** What the entity's write-restricted fields add to the form. */
    private final FrontendRestrictedWritesEmission restricted;

    /** The to-one relationships the form lets the viewer choose. */
    private FrontendPickers pickers;

    /** How the Vaadin form's fields are declared and its submitted values assembled. */
    private FrontendVaadinWrites writes;

    /** What the entity's image renditions add to the list: a picture leading every row. */
    private final FrontendThumbnails thumbnails;

    /** The entity's picture, handed on to the htmx controller; {@code null} when it declares none. */
    private final @Nullable ImageRenditionSet images;

    /** The entity's attachments, each one clients may write to offered as an upload on the form. */
    private final StoreFileConfigs storeFiles;

    /** Whether the form offers uploads, through a generated attachment accessor. */
    private final boolean rendersAttachments;

    /** The ordered-children editors the form shows below the record. */
    private final List<FrontendChildrenEditors.Editor> editors;

    /**
     * Creates a frontend view generator for one entity.
     *
     * @param metadata           the entity metadata
     * @param processorName      the originating processor name
     * @param directive          the neutral frontend directive
     * @param readOnlyFieldNames the entity's read-only field names, excluded from
     *                           the editable form
     */
    public FrontendViewGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendDirective directive,
        final Set<String> readOnlyFieldNames) {

        this(metadata, processorName, directive, readOnlyFieldNames, ExportConfig.disabled(), LiveConfig.disabled(),
            StoreFileConfigs.none());
    }

    /**
     * Creates a generator that also live-updates the views when the entity exposes
     * a change stream.
     *
     * @param metadata           the entity metadata
     * @param processorName      the canonical processor name
     * @param directive          the resolved frontend directive
     * @param readOnlyFieldNames the read-only field names excluded from the
     *                           editable form
     * @param exportConfig       the resolved {@code @Export} configuration
     * @param liveConfig         the live-update inputs — whether the entity exposes a
     *                           change stream and, for a client-bound view, the remote
     *                           service and base path its feed connects to
     * @param storeFiles         the entity's attachments: the first declaring image
     *                           renditions is the picture every list row leads with, and
     *                           each one clients may write to gets an upload on the form
     */
    public FrontendViewGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendDirective directive,
        final Set<String> readOnlyFieldNames, final ExportConfig exportConfig, final LiveConfig liveConfig,
        final StoreFileConfigs storeFiles) {

        this.exportConfig = exportConfig;
        this.storeFiles = storeFiles;
        this.images = storeFiles.firstImageRenditionSet().orElse(null);
        this.thumbnails = new FrontendThumbnails(images);
        this.metadata = metadata;
        this.processorName = processorName;
        this.directive = directive;
        this.liveConfig = liveConfig;
        this.binding = new FrontendBinding(metadata, directive);
        this.view = FrontendViewModel.of(metadata, readOnlyFieldNames);
        this.ownership = new FrontendOwnershipEmission(metadata, binding, view);
        this.restricted = new FrontendRestrictedWritesEmission(metadata);
        this.pickers = FrontendPickers.of(metadata, ownership.inputFields(view.fields()));
        this.writes = new FrontendVaadinWrites(metadata, binding, ownership.inputFields(view.fields()), ownership,
            restricted, pickers);
        final boolean clientVaadin = binding.clientBound() && directive.emitsFor(FrontendViewModel.VAADIN);
        this.rendersTransitions = clientVaadin && metadata.hasStateMachine();
        this.rendersActions = clientVaadin && FrontendActionAccessorGenerator.hasRenderableActions(metadata);
        this.rendersRelationships
            = clientVaadin && FrontendRelationshipAccessorGenerator.hasLinkableRelations(metadata);
        this.rendersRestore = directive.emitsFor(FrontendViewModel.VAADIN) && metadata.restorable();
        this.rendersLive = directive.live() && (liveConfig.streamExposed() || binding.clientBound());
        this.rendersAttachments = FrontendAttachmentAccessorGenerator.applies(binding, storeFiles);
        this.editors = FrontendChildrenEditors.of(metadata, binding);
    }

    /**
     * Offers the list's declared filters, resolved against the filter surface the backend serves.
     *
     * <p>
     * A separate step rather than a constructor argument, because the view model alone cannot know which filters the
     * backend serves; a generator never given the surface offers no filter.
     * </p>
     *
     * {@snippet :
     *
     * new FrontendViewGenerator(metadata, "proc.Name", directive, Set.of()).filteredBy(servable).appendTo(sink);
     * }
     *
     * @param  filterSurface the filter surface the backend serves.
     * @return               this generator.
     */
    public FrontendViewGenerator filteredBy(final QueryConfig filterSurface) {

        this.servable = filterSurface;
        this.view = view.withFacets(ListFacets.resolve(view, filterSurface).facets());
        return this;
    }

    /**
     * Lets the web forms search the rows of a to-one relationship by typing, where the related entity can filter by
     * the property that labels its rows.
     *
     * <p>
     * A separate step, like {@link #filteredBy}, because the related entity is read through the compiler's view of
     * it; a generator never given the environment lists every row the form offers.
     * </p>
     *
     * {@snippet :
     *
     * new FrontendViewGenerator(metadata, "proc.Name", directive, Set.of()).searchedThrough(env).appendTo(sink);
     * }
     *
     * @param  environment the host compiler services, or {@code null} when unavailable.
     * @return             this generator.
     */
    public FrontendViewGenerator searchedThrough(final @Nullable SourceEnvironment environment) {

        final List<FrontendFieldModel> inputs = ownership.inputFields(view.fields());
        this.pickers = pickers.searching(FrontendPickerSearches.resolve(metadata, inputs, environment));
        this.writes = new FrontendVaadinWrites(metadata, binding, inputs, ownership, restricted, pickers);
        return this;
    }

    /**
     * Appends the generated frontend files for every requested backend.
     *
     * @param sink the collector receiving the generated files
     */
    public void appendTo(final List<JavaFile> sink) {

        sink.add(dataAccessor());

        sink.addAll(FrontendFilterAccessorGenerator.filesFor(metadata, processorName, binding, view, servable,
            frontendType(FILTER_ACCESSOR_SUFFIX)));
        appendControlAccessors(sink);

        sink.addAll(FrontendPickerAccessorGenerator.filesFor(metadata, processorName, binding, pickers, directive));

        if (directive.emitsFor(FrontendViewModel.VAADIN)) {

            sink.add(vaadinListView());
            sink.add(vaadinFormView());
            sink.add(
                new FrontendRouteRegistrarGenerator(metadata, processorName, view, simpleName(ROUTE_REGISTRAR_SUFFIX),
                    frontendType(LIST_VIEW_SUFFIX), frontendType(FORM_VIEW_SUFFIX)).generate());
        }

        if (directive.emitsFor(FrontendViewModel.HTMX)) {

            appendHtmx(sink);
        }
    }

    private void appendControlAccessors(final List<JavaFile> sink) {

        if (rendersTransitions) {

            sink.add(transitionAccessor());
        }

        if (rendersActions) {

            sink.add(actionAccessor());
        }

        if (rendersRelationships) {

            sink.add(relationshipAccessor());
        }

        if (rendersAttachments) {

            sink.add(new FrontendAttachmentAccessorGenerator(metadata, processorName, binding, storeFiles,
                metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(ATTACHMENT_ACCESSOR_SUFFIX)).generate());
        }

        if (rendersRestore) {

            sink.add(new FrontendRestoreAccessorGenerator(metadata, processorName, binding,
                metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(RESTORE_ACCESSOR_SUFFIX)).generate());
        }
    }

    private void appendHtmx(final List<JavaFile> sink) {

        sink.add(new FrontendHtmxControllerGenerator(metadata, processorName, binding, view,
            new FrontendHtmxLinks(exportConfig, rendersLive && !binding.clientBound(), images), rendersAttachments,
            pickers, editors).generate());

        if (!editors.isEmpty()) {

            sink.add(new FrontendHtmxChildren(metadata, processorName, editors, view.uiBasePath()).generate());
        }

        if (rendersAttachments) {

            sink.add(new FrontendHtmxAttachments(metadata, processorName, frontendType(ATTACHMENT_ACCESSOR_SUFFIX),
                view.uiBasePath()).generate());
        }
    }

    private JavaFile dataAccessor() {

        final ClassName model = binding.modelType();
        final TypeName idType = metadata.boxedIdType();

        final TypeSpec type = TypeSpec.classBuilder(simpleName(DATA_ACCESSOR_SUFFIX))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_DATA_ACCESSOR, model, idType))
            .addField(binding.delegateType(), DATA_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(accessorConstructor())
            .addMethod(accessorFindAll(model))
            .addMethod(accessorFindById(model, idType))
            .addMethod(accessorDeleteById(idType))
            .addMethod(accessorIdOf(model, idType))
            .build();
        return file(type);
    }

    private MethodSpec accessorConstructor() {

        return binding.bindDelegate(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC)).build();
    }

    private MethodSpec accessorFindAll(final ClassName model) {

        return MethodSpec.methodBuilder("findAll")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, model))
            .addStatement(RETURN_CODE, binding.findAllCall())
            .build();
    }

    private MethodSpec accessorFindById(final ClassName model, final TypeName idType) {

        return MethodSpec.methodBuilder("findById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(model)
            .addParameter(idType, "id", Modifier.FINAL)
            .addStatement(RETURN_CODE, binding.findByIdCall())
            .build();
    }

    private MethodSpec accessorDeleteById(final TypeName idType) {

        return MethodSpec.methodBuilder("deleteById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType, "id", Modifier.FINAL)
            .addStatement("$L", binding.deleteByIdCall())
            .build();
    }

    private MethodSpec accessorIdOf(final ClassName model, final TypeName idType) {

        return MethodSpec.methodBuilder("idOf")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addParameter(model, MODEL_PARAM, Modifier.FINAL)
            .addStatement("return model.getId()")
            .build();
    }

    private JavaFile transitionAccessor() {

        return new FrontendTransitionAccessorGenerator(metadata, processorName, binding.clientType(),
            metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(TRANSITION_ACCESSOR_SUFFIX)).generate();
    }

    private JavaFile actionAccessor() {

        return new FrontendActionAccessorGenerator(metadata, processorName, binding.clientType(),
            metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(ACTION_ACCESSOR_SUFFIX)).generate();
    }

    private JavaFile relationshipAccessor() {

        return new FrontendRelationshipAccessorGenerator(metadata, processorName, binding.clientType(),
            metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(RELATIONSHIP_ACCESSOR_SUFFIX)).generate();
    }

    /**
     * Adds the download controls the entity's {@code @Export} declares, so
     * the generated list view offers the same formats the endpoints serve.
     *
     * <p>
     * The controls resolve against the entity's REST base rather than its
     * view route, because a download is served by the generated export
     * endpoint, not by a view.
     * </p>
     *
     * @param constructor the list-view constructor being assembled.
     */
    private void addExportControls(final MethodSpec.Builder constructor) {

        final List<String> extensions = FrontendExportActions.extensions(exportConfig);

        if (extensions.isEmpty()) {

            return;
        }
        final CodeBlock.Builder formats = CodeBlock.builder().add(LIST_OPEN, ClassName.get(List.class));

        for (int i = 0; i < extensions.size(); i++) {

            if (i > 0) {

                formats.add(", ");
            }
            formats.add("$S", extensions.get(i));
        }
        constructor.addStatement("enableExports($L, $L)", FrontendApiPrefix.resource(metadata.restPath()),
            formats.add(")").build());
    }

    /**
     * Leads every row with the record's picture, drawn from the entity's image renditions.
     *
     * <p>
     * The rendition set is read from the constant the view declares; the address resolves under the API
     * prefix, where the generated rendition read is mounted. A row with no label describes its picture
     * by the entity's own name, translated like every other word of the view.
     * </p>
     *
     * @param constructor the list-view constructor being assembled.
     */
    private void addThumbnails(final MethodSpec.Builder constructor) {

        if (!thumbnails.applies()) {

            return;
        }
        constructor.addStatement("enableThumbnails($N, $L, $T.entity($S, $S))", FrontendThumbnails.CONSTANT,
            FrontendApiPrefix.resource(metadata.restPath()), FrontendClassNames.VAADIN_ENTITY_TEXT,
            metadata.entitySimpleName(), metadata.entitySimpleName());
    }

    // The prefix is taken only by a view that links to an endpoint: an unused constructor parameter
    // would be one more thing a hand-written subclass has to pass for nothing.
    private boolean linksToApi() {

        return thumbnails.applies() || !FrontendExportActions.extensions(exportConfig).isEmpty();
    }

    private void addLiveParameters(final MethodSpec.Builder constructor) {

        if (!rendersLive) {

            return;
        }

        if (binding.clientBound()) {

            constructor.addParameter(FrontendClassNames.CLIENT_STREAM_TRANSPORT, STREAM_TRANSPORT_PARAM,
                Modifier.FINAL);
        } else {

            constructor.addParameter(FrontendClassNames.CHANGE_FEED_PORT, CHANGE_FEED_PARAM, Modifier.FINAL);
            constructor.addParameter(
                ParameterizedTypeName.get(FrontendClassNames.OBJECT_PROVIDER, FrontendClassNames.TENANT_CONTEXT),
                TENANT_PROVIDER_PARAM, Modifier.FINAL);
        }
    }

    private void addLiveSubscription(final MethodSpec.Builder constructor) {

        if (!rendersLive) {

            return;
        }

        if (binding.clientBound()) {

            constructor.addStatement("enableLive(onChange -> $N.stream($S, $S, onChange)::cancel)",
                STREAM_TRANSPORT_PARAM, liveConfig.clientService(), liveConfig.streamPath());
        } else {

            constructor.addStatement("enableLive(new $T($N, $S, $N.getIfAvailable()))",
                FrontendClassNames.CHANGE_FEED_LIVE_FEED, CHANGE_FEED_PARAM, metadata.entitySimpleName(),
                TENANT_PROVIDER_PARAM);
        }
    }

    private JavaFile vaadinListView() {

        final ClassName model = binding.modelType();
        final TypeName idType = metadata.boxedIdType();
        final ClassName accessorType = frontendType(DATA_ACCESSOR_SUFFIX);
        final ClassName formType = frontendType(FORM_VIEW_SUFFIX);

        final List<OptionalControl> controls = activeControls();
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(accessorType, ACCESSOR_FIELD, Modifier.FINAL);

        for (final OptionalControl control: controls) {

            constructor.addParameter(frontendType(control.accessorSuffix()), control.param(), Modifier.FINAL);
        }
        addLiveParameters(constructor);

        if (linksToApi()) {

            constructor.addParameter(FrontendApiPrefix.parameter());
        }
        addViewerParameter(constructor);
        constructor.addCode(listSuperCall(model, formType));

        for (final OptionalControl control: controls) {

            constructor.addStatement("$N($N)", control.enableMethod(), control.param());
        }
        addThumbnails(constructor);
        addExportControls(constructor);
        addLiveSubscription(constructor);

        if (ownership.applies()) {

            constructor.addStatement("final $T viewer = $N.currentViewer()", FrontendClassNames.UI_VIEWER,
                FrontendOwnershipEmission.VIEWERS);
            constructor.addStatement("enableRowGate(row -> $N.canWrite(viewer, $L))",
                FrontendOwnershipEmission.CONSTANT, ownership.ownerOf(CodeBlock.of("row")));
        }

        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName(LIST_VIEW_SUFFIX))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(routeAnnotation(view.route()))
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.VAADIN_MENU)
                .addMember("title", "$S", view.menuTitle())
                .build())
            .superclass(ParameterizedTypeName.get(FrontendClassNames.ABSTRACT_ENTITY_LIST_VIEW, model, idType))
            .addField(serialVersionUid());
        addOwnershipConstant(type);

        if (thumbnails.applies()) {

            type.addField(thumbnails.field());
        }
        return file(type.addMethod(constructor.build()).build());
    }

    private void addViewerParameter(final MethodSpec.Builder constructor) {

        if (ownership.applies()) {

            ownership.addViewerParameter(constructor);
        }
    }

    private void addOwnershipConstant(final TypeSpec.Builder type) {

        if (ownership.applies()) {

            type.addField(ownership.ruleField());
        }
    }

    private List<OptionalControl> activeControls() {

        final List<OptionalControl> controls = new ArrayList<>(4);

        controls.addAll(FrontendFilterAccessorGenerator.controlsFor(view, FILTER_ACCESSOR_SUFFIX, FILTERS_PARAM));

        if (rendersTransitions) {

            controls.add(new OptionalControl(TRANSITION_ACCESSOR_SUFFIX, TRANSITIONS_PARAM, "enableTransitions"));
        }

        if (rendersActions) {

            controls.add(new OptionalControl(ACTION_ACCESSOR_SUFFIX, ACTIONS_PARAM, "enableActions"));
        }

        if (rendersRelationships) {

            controls.add(new OptionalControl(RELATIONSHIP_ACCESSOR_SUFFIX, RELATIONSHIPS_PARAM, "enableRelationships"));
        }

        if (rendersRestore) {

            controls.add(new OptionalControl(RESTORE_ACCESSOR_SUFFIX, RESTORE_PARAM, "enableRestore"));
        }
        return controls;
    }

    private CodeBlock listSuperCall(final ClassName model, final ClassName formType) {

        final CodeBlock.Builder columns = CodeBlock.builder().add(LIST_OPEN, FrontendClassNames.LIST);
        boolean first = true;

        for (final FrontendFieldModel field: view.columnFields()) {

            if (!first) {

                columns.add(", ");
            }
            columns.add(COLUMN_SPEC, FrontendClassNames.FRONTEND_COLUMN, field.name(), field.label(), model,
                binding.accessor(field.name(), field.type()));
            first = false;
        }
        columns.add(")");
        // The declared label travels as the fallback, so an application that translates nothing
        // renders exactly what its annotations said.
        final CodeBlock translatedColumns = CodeBlock.of("$T.columns($S, $L)", FrontendClassNames.VAADIN_ENTITY_TEXT,
            metadata.entitySimpleName(), columns.build());

        return CodeBlock.builder()
            .addStatement(
                "super($N, $L,\n    () -> $T.getCurrent().navigate($T.class),\n"
                    + "    model -> $T.getCurrent().navigate($T.class, $T.valueOf($N.idOf(model))))",
                ACCESSOR_FIELD, translatedColumns, FrontendClassNames.VAADIN_UI, formType, FrontendClassNames.VAADIN_UI,
                formType, ClassName.get(String.class), ACCESSOR_FIELD)
            .build();
    }

    private JavaFile vaadinFormView() {

        final ClassName model = binding.modelType();
        final ClassName listType = frontendType(LIST_VIEW_SUFFIX);
        final ClassName accessorType = frontendType(DATA_ACCESSOR_SUFFIX);

        final MethodSpec.Builder constructor
            = binding.writeParameter(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC))
                .addParameter(accessorType, ACCESSOR_FIELD, Modifier.FINAL);

        if (ownership.applies() || restricted.applies()) {

            constructor.addParameter(FrontendClassNames.UI_VIEWER_SOURCE, FrontendOwnershipEmission.VIEWERS,
                Modifier.FINAL);
        }

        if (rendersAttachments) {

            constructor.addParameter(frontendType(ATTACHMENT_ACCESSOR_SUFFIX), ATTACHMENTS_PARAM, Modifier.FINAL);
        }

        if (pickers.applies()) {

            constructor.addParameter(pickers.accessorType(), FrontendPickers.PARAM, Modifier.FINAL);
        }
        addEditorParameters(constructor);
        constructor.addCode(formSuperCall(model, listType));
        addEditors(constructor);

        if (rendersAttachments) {

            constructor.addStatement(ADD_WIDGET, FrontendClassNames.ATTACHMENT_UPLOADS, metadata.entitySimpleName(),
                ATTACHMENTS_PARAM, FrontendCoercion.coerce(CodeBlock.of("id"), metadata.boxedIdType()));
        }

        if (restricted.applies()) {

            constructor.addStatement("enableRestrictedWrites(new $T($N.currentViewer(), $N))",
                FrontendClassNames.RESTRICTED_FORM_GATE, FrontendOwnershipEmission.VIEWERS,
                FrontendRestrictedWritesEmission.CONSTANT);
        }

        if (ownership.applies()) {

            constructor.addStatement("enableOwnership($N.currentViewer(), $N, $S, $L)",
                FrontendOwnershipEmission.VIEWERS, FrontendOwnershipEmission.CONSTANT, ownership.ownerName(),
                ownership.ownerOf());
        }

        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName(FORM_VIEW_SUFFIX))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(routeAnnotation(view.formRoute()))
            .superclass(ParameterizedTypeName.get(FrontendClassNames.ABSTRACT_ENTITY_FORM_VIEW, model))
            .addField(serialVersionUid());
        addOwnershipConstant(type);

        if (restricted.applies()) {

            type.addField(restricted.ruleField());
        }
        return file(type.addMethod(constructor.build())
            .addMethod(writes.assembleMethod())
            .addMethod(writes.assembleForUpdateMethod())
            .build());
    }

    private void addEditorParameters(final MethodSpec.Builder constructor) {

        for (final FrontendChildrenEditors.Editor editor: editors) {

            constructor.addParameter(editor.accessor(), editor.param(), Modifier.FINAL);
        }
    }

    private void addEditors(final MethodSpec.Builder constructor) {

        for (final FrontendChildrenEditors.Editor editor: editors) {

            constructor.addStatement(ADD_WIDGET, FrontendClassNames.CHILDREN_EDITOR, metadata.entitySimpleName(),
                editor.param(), FrontendCoercion.coerce(CodeBlock.of("id"), metadata.boxedIdType()));
        }
    }

    private CodeBlock formSuperCall(final ClassName model, final ClassName listType) {

        final CodeBlock translatedFields = CodeBlock.of("$T.fields($S, $L)", FrontendClassNames.VAADIN_ENTITY_TEXT,
            metadata.entitySimpleName(), writes.formFields(model));

        final CodeBlock idFromRoute = FrontendCoercion.coerce(CodeBlock.of("id"), metadata.boxedIdType());
        final CodeBlock createBody = writes.createCall();
        final CodeBlock updateBody = writes.updateCall();

        return CodeBlock.builder()
            .add("super($L,\n", translatedFields)
            .add("    values -> {\n")
            .add(writeThenNavigate(binding.capturedSaveCall(createBody), listType))
            .add("    (id, values) -> {\n")
            .add(writeThenNavigate(binding.capturedUpdateCall(idFromRoute, updateBody), listType))
            .add("    id -> $N.findById($L),\n", ACCESSOR_FIELD, idFromRoute)
            .addStatement("    () -> $T.getCurrent().navigate($T.class))", FrontendClassNames.VAADIN_UI, listType)
            .build();
    }

    private CodeBlock writeThenNavigate(final CodeBlock writeCall, final ClassName listType) {

        return CodeBlock.builder()
            .add("        $L;\n", writeCall)
            .add("        $T.getCurrent().navigate($T.class);\n", FrontendClassNames.VAADIN_UI, listType)
            .add("    },\n")
            .build();
    }

    private FieldSpec serialVersionUid() {

        return FieldSpec.builder(TypeName.LONG, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .addAnnotation(Serial.class)
            .initializer("1L")
            .build();
    }

    private AnnotationSpec routeAnnotation(final String route) {

        return AnnotationSpec.builder(FrontendClassNames.VAADIN_ROUTE)
            .addMember(VALUE, "$S", route)
            .addMember("registerAtStartup", "false")
            .build();
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    private ClassName frontendType(final String suffix) {

        return ClassName.get(metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(suffix));
    }

    private String simpleName(final String suffix) {

        return metadata.entitySimpleName() + suffix;
    }

    private JavaFile file(final TypeSpec type) {

        return JavaFile.builder(metadata.packageName() + FRONTEND_SUBPACKAGE, type)
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * One optional per-row (or trash-grid) control the generated Vaadin list view
     * wires: the accessor-type suffix used to resolve its generated seam
     * implementation, the constructor parameter name, and the {@code enable*} base
     * method the constructor invokes to install it.
     *
     * @param accessorSuffix the generated accessor class-name suffix
     * @param param          the constructor parameter name
     * @param enableMethod   the {@code AbstractEntityListView} enable-method name
     */
    record OptionalControl(String accessorSuffix, String param, String enableMethod) {}

    /**
     * The live-update inputs for a generated view: whether the entity exposes a
     * change stream, and — for a client-bound view — the remote logical service and
     * client base path its Server-Sent-Events feed connects to.
     *
     * @param streamExposed  whether the entity exposes a change stream through
     *                       {@code @ExposeStream}
     * @param clientService  the remote logical service a client-bound feed connects
     *                       to, empty when service-bound
     * @param clientBasePath the client base path a client-bound feed's stream
     *                       endpoint hangs off, empty when service-bound
     */
    record LiveConfig(boolean streamExposed, String clientService, String clientBasePath) {

        /**
         * Returns the disabled configuration — no stream exposed and no client
         * streaming coordinates.
         *
         * @return the disabled live configuration
         */
        static LiveConfig disabled() {

            return new LiveConfig(false, "", "");
        }

        /**
         * Returns the change-feed path a client-bound feed connects to: the client
         * base path with the stream segment appended.
         *
         * @return the client stream path
         */
        String streamPath() {

            return clientBasePath + STREAM_PATH_SUFFIX;
        }
    }
}
