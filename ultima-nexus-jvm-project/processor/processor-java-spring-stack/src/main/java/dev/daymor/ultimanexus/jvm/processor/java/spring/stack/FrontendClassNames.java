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

import java.io.IOException;
import java.io.UncheckedIOException;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's frontend
 * rendering seams emitted into generated per-entity view glue.
 *
 * <p>
 * Mirrors the {@link ClientClassNames} convention: the frontend view
 * generators reference these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs. The neutral
 * {@code FrontendDataAccessor} lives in the application contract so both the
 * Vaadin and htmx backends share it; the Vaadin base views and the htmx
 * view-model support live in their own infrastructure packages.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(FrontendClassNames.FRONTEND_DATA_ACCESSOR, "accessor").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class FrontendClassNames {

    /** {@code FrontendDataAccessor} — the neutral CRUD seam both backends read. */
    public static final ClassName FRONTEND_DATA_ACCESSOR = ClassName.get(Packages.CONTRACT_UI, "FrontendDataAccessor");

    /** {@code FrontendFilterAccessor} — the seam a generated list reads its filters through. */
    public static final ClassName FRONTEND_FILTER_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendFilterAccessor");

    /** {@code FrontendListFilter} — what a generated list is narrowed to. */
    public static final ClassName FRONTEND_LIST_FILTER = ClassName.get(Packages.CONTRACT_UI, "FrontendListFilter");

    /** {@code FrontendFacet} — one filter a generated list offers. */
    public static final ClassName FRONTEND_FACET = ClassName.get(Packages.CONTRACT_UI, "FrontendFacet");

    /** {@code FrontendOptions} — turns related rows or enum constants into filter values. */
    public static final ClassName FRONTEND_OPTIONS = ClassName.get(Packages.CONTRACT_UI, "FrontendOptions");

    /** {@code @Nullable} — marks a generated parameter that may be absent. */
    public static final ClassName NULLABLE = ProcessorClassNames.NULLABLE;

    /** {@code FrontendOption} — one choice a drop-down offers. */
    public static final ClassName FRONTEND_OPTION = ClassName.get(Packages.CONTRACT_UI, "FrontendOption");

    /** {@code FrontendPicker} — turns the identifier a form submitted into the related row. */
    public static final ClassName FRONTEND_PICKER = ClassName.get(Packages.CONTRACT_UI, "FrontendPicker");

    /** {@code FrontendPickerSearch} — how a picker finds its rows by typing. */
    public static final ClassName FRONTEND_PICKER_SEARCH = ClassName.get(Packages.CONTRACT_UI, "FrontendPickerSearch");

    /** {@code FilterCriterion} — one criterion of a filter request. */
    public static final ClassName FILTER_CRITERION = ClassName.get(Packages.CONTRACT_FILTER, "FilterCriterion");

    /** {@code Operator} — the comparison a criterion applies. */
    public static final ClassName OPERATOR = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "Operator");

    /** {@code ListReadable} — carries the default cap of an unpaged read. */
    public static final ClassName LIST_READABLE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.readable", "ListReadable");

    /** {@code java.util.ArrayList} — the criteria accumulator. */
    public static final ClassName ARRAY_LIST = ClassName.get(Packages.JAVA_UTIL, "ArrayList");

    /** {@code MultiValueMap} — the query parameters an htmx list reads its filters from. */
    public static final ClassName MULTI_VALUE_MAP = ClassName.get("org.springframework.util", "MultiValueMap");

    /** {@code MultiValueMap<String, String>} — the query string a filtered list reads its selection from. */
    public static final ParameterizedTypeName STRING_MULTI_VALUE_MAP
        = ParameterizedTypeName.get(MULTI_VALUE_MAP, ClassName.get(String.class), ClassName.get(String.class));

    /** {@code HtmxListFilters} — the htmx list's filter model. */
    public static final ClassName HTMX_LIST_FILTERS = ClassName.get(Packages.HTMX, "HtmxListFilters");

    /** The bridge collecting a reactive service result for a synchronous view. */
    public static final ClassName REACTIVE_FRONTEND_BRIDGE
        = ClassName.get(Packages.WEBFLUX_SERVICE, "ReactiveFrontendBridge");

    /** {@code FrontendHistoryAccessor} — the neutral audit-trail read seam both backends read. */
    public static final ClassName FRONTEND_HISTORY_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendHistoryAccessor");

    /** {@code AbstractEntityHistoryView} — the Vaadin timeline base the generated history view extends. */
    public static final ClassName ABSTRACT_ENTITY_HISTORY_VIEW
        = ClassName.get(Packages.VAADIN, "AbstractEntityHistoryView");

    /** {@code HistoryPort} — the in-process disclosing read a service-bound history accessor calls. */
    public static final ClassName HISTORY_PORT = ClassName.get(Packages.CONTRACT_HISTORY, "HistoryPort");

    /** {@code ReactiveHistoryPort} — the in-process disclosing read a service-bound history accessor calls. */
    public static final ClassName REACTIVE_HISTORY_PORT
        = ClassName.get(Packages.CONTRACT_HISTORY, "ReactiveHistoryPort");

    /** {@code HistoryQuery} — the trail-read scope. */
    public static final ClassName HISTORY_QUERY = ClassName.get(Packages.CONTRACT_HISTORY, "HistoryQuery");

    /** {@code AuditedRef} — the audited-entity reference a trail read names. */
    public static final ClassName AUDITED_REF = ClassName.get(Packages.CONTRACT_HISTORY, "AuditedRef");

    /** {@code HistoryRevisionView} — the flat revision shape the timeline renders. */
    public static final ClassName HISTORY_REVISION_VIEW
        = ClassName.get(Packages.CONTRACT_HISTORY, "HistoryRevisionView");

    /** {@code PageRequest} — the trail page a service-bound accessor reads. */
    public static final ClassName PAGE_REQUEST = ClassName.get(Packages.CONTRACT_PAGINATION, "PageRequest");

    /** The neutral unfiltered-listing request. */
    public static final ClassName FILTER_REQUEST = ClassName.get(Packages.CONTRACT_FILTER, "FilterRequest");

    /** The neutral find-all query carrying page, order and fetch plan. */
    public static final ClassName FIND_ALL_QUERY = ClassName.get(Packages.CONTRACT_PAGINATION, "FindAllQuery");

    /** The relationship paths a read fetches with its rows. */
    public static final ClassName FETCH_PLAN = ClassName.get(Packages.CONTRACT_PAGINATION, "FetchPlan");

    /** The neutral sort order. */
    public static final ClassName ORDER = ClassName.get(Packages.CONTRACT_PAGINATION, "Order");

    /** {@code UiAction} — one neutral control a generated view offers. */
    public static final ClassName UI_ACTION = ClassName.get(Packages.CONTRACT_UI, "UiAction");

    /** {@code UiActionKind} — the neutral intent a renderer dispatches on. */
    public static final ClassName UI_ACTION_KIND = ClassName.get(Packages.CONTRACT_UI, "UiActionKind");

    /** {@code UiImageRendition} — the neutral rendition set a list thumbnail is drawn from. */
    public static final ClassName UI_IMAGE_RENDITION = ClassName.get(Packages.CONTRACT_UI, "UiImageRendition");

    /** {@code UiImageRendition.Variant} — one rendition of the set, with its width. */
    public static final ClassName UI_IMAGE_RENDITION_VARIANT = UI_IMAGE_RENDITION.nestedClass("Variant");

    /** {@code HtmxThumbnail} — adds each row's picture to an htmx list model. */
    public static final ClassName HTMX_THUMBNAIL = ClassName.get(Packages.HTMX, "HtmxThumbnail");

    /** {@code FrontendTransitionAccessor} — the neutral lifecycle-transition seam a state-machine view drives. */
    public static final ClassName FRONTEND_TRANSITION_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendTransitionAccessor");

    /** {@code FrontendActionAccessor} — the neutral business-action seam an action-declaring view drives. */
    public static final ClassName FRONTEND_ACTION_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendActionAccessor");

    /** {@code FrontendRelationshipAccessor} — the neutral relationship link/unlink seam a view drives. */
    public static final ClassName FRONTEND_RELATIONSHIP_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendRelationshipAccessor");

    /** {@code FrontendRestoreAccessor} — the neutral soft-delete trash-and-restore seam a view drives. */
    public static final ClassName FRONTEND_RESTORE_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendRestoreAccessor");

    /** {@code AbstractEntityListView} — the Vaadin list-view base a subclass extends. */
    public static final ClassName ABSTRACT_ENTITY_LIST_VIEW = ClassName.get(Packages.VAADIN, "AbstractEntityListView");

    /** {@code AbstractEntityFormView} — the Vaadin form-view base a subclass extends. */
    public static final ClassName ABSTRACT_ENTITY_FORM_VIEW = ClassName.get(Packages.VAADIN, "AbstractEntityFormView");

    /** {@code RestrictedFormGate} — what an entity's write-restricted fields do to its Vaadin form. */
    public static final ClassName RESTRICTED_FORM_GATE = ClassName.get(Packages.VAADIN, "RestrictedFormGate");

    /** {@code AbstractGeneratedRouteRegistrar} — the Vaadin escape-hatch route-registrar base a subclass extends. */
    public static final ClassName GENERATED_ROUTE_REGISTRAR
        = ClassName.get(Packages.VAADIN, "AbstractGeneratedRouteRegistrar");

    /** {@code IndexView} — the Vaadin default landing view the generated app root registrar mounts at path "". */
    public static final ClassName VAADIN_INDEX_VIEW = ClassName.get(Packages.VAADIN, "IndexView");

    /** {@code FrontendColumn} — a Vaadin list-view column spec. */
    public static final ClassName FRONTEND_COLUMN = ClassName.get(Packages.VAADIN, "FrontendColumn");

    /** {@code FrontendFormField} — a Vaadin form-view field spec. */
    public static final ClassName FRONTEND_FORM_FIELD = ClassName.get(Packages.VAADIN, "FrontendFormField");

    /** {@code UI} — Vaadin's per-session UI, used for programmatic navigation. */
    public static final ClassName VAADIN_UI = ClassName.get(Packages.VAADIN_COMPONENT, "UI");

    /** {@code Route} — Vaadin's route-mapping annotation on a view. */
    public static final ClassName VAADIN_ROUTE = ClassName.get(Packages.VAADIN_ROUTER, "Route");

    /** {@code PageTitle} — Vaadin's browser-tab title annotation on a view. */
    public static final ClassName VAADIN_PAGE_TITLE = ClassName.get(Packages.VAADIN_ROUTER, "PageTitle");

    /** {@code Menu} — Vaadin's side-navigation menu-entry annotation on a view. */
    public static final ClassName VAADIN_MENU = ClassName.get(Packages.VAADIN_ROUTER, "Menu");

    /** {@code AbstractContentView} — the Vaadin content/dashboard-view base a page subclass extends. */
    public static final ClassName ABSTRACT_CONTENT_VIEW = ClassName.get(Packages.VAADIN, "AbstractContentView");

    /** {@code ContentBlock} — a Vaadin content-view static block spec. */
    public static final ClassName CONTENT_BLOCK = ClassName.get(Packages.VAADIN, "ContentBlock");

    /** {@code ContentBlock.Kind} — the content-block rendering kind. */
    public static final ClassName CONTENT_BLOCK_KIND = CONTENT_BLOCK.nestedClass("Kind");

    /** {@code HtmxViewSupport} — the htmx model-building support delegated to. */
    public static final ClassName HTMX_VIEW_SUPPORT = ClassName.get(Packages.HTMX, "HtmxViewSupport");

    /**
     * The marker stamped on a controller that answers with rendered HTML.
     * Used instead of {@code @Controller} so the rendered-failure advice can select
     * the pages without also selecting every {@code @RestController}, which Spring
     * meta-annotates with {@code @Controller}.
     */
    public static final ClassName HTMX_VIEW = ClassName.get(Packages.HTMX, "HtmxView");

    /** {@code HtmxColumn} — an htmx list-table column spec. */
    public static final ClassName HTMX_COLUMN = ClassName.get(Packages.HTMX, "HtmxColumn");

    /** {@code VaadinEntityText} — translates an application's own entity and field words. */
    public static final ClassName VAADIN_ENTITY_TEXT = ClassName.get(Packages.VAADIN, "VaadinEntityText");

    /** {@code HtmxEntityText} — translates an application's own entity and field words. */
    public static final ClassName HTMX_ENTITY_TEXT = ClassName.get(Packages.HTMX, "HtmxEntityText");

    /** {@code UiTextResolver} — the seam a declared word is translated through. */
    public static final ClassName UI_TEXT_RESOLVER = ClassName.get(Packages.CONTRACT_UI, "UiTextResolver");

    /** {@code HtmxField} — an htmx form-field spec. */
    public static final ClassName HTMX_FIELD = ClassName.get(Packages.HTMX, "HtmxField");

    /** {@code HtmxContentBlock} — an htmx content-page block spec. */
    public static final ClassName HTMX_CONTENT_BLOCK = ClassName.get(Packages.HTMX, "HtmxContentBlock");

    /** {@code HtmxNavRegistry} — the shared htmx navigation registry a controller registers with. */
    public static final ClassName HTMX_NAV_REGISTRY = ClassName.get(Packages.HTMX, "HtmxNavRegistry");

    /** {@code HtmxDashboardSupport} — the htmx dashboard model-building support delegated to. */
    public static final ClassName HTMX_DASHBOARD_SUPPORT = ClassName.get(Packages.HTMX, "HtmxDashboardSupport");

    /** {@code HtmxDashboardSection} — one embedded entity section of an htmx dashboard. */
    public static final ClassName HTMX_DASHBOARD_SECTION = ClassName.get(Packages.HTMX, "HtmxDashboardSection");

    /** {@code java.util.List} — the container for column and field lists. */
    public static final ClassName LIST = ClassName.get(Packages.JAVA_UTIL, "List");

    /** {@code java.util.Map} — the Thymeleaf model an htmx controller returns. */
    public static final ClassName MAP = ClassName.get(Packages.JAVA_UTIL, "Map");

    /** {@code @Controller} — the Spring MVC stereotype on an htmx controller. */
    public static final ClassName CONTROLLER = ClassName.get(Packages.SPRING_STEREOTYPE, "Controller");

    /** {@code @Component} — the Spring stereotype on the shared data-accessor bean. */
    public static final ClassName COMPONENT = ClassName.get(Packages.SPRING_STEREOTYPE, "Component");

    /** {@code @Value} — injects the configured api prefix into a live htmx controller. */
    public static final ClassName SPRING_VALUE = ClassName.get(Packages.SPRING_FACTORY_ANNOTATION, "Value");

    /** {@code Component} — the Vaadin component supertype embedded views are passed as. */
    public static final ClassName VAADIN_COMPONENT_TYPE
        = ClassName.get(Packages.VAADIN_COMPONENT, COMPONENT.simpleName());

    /** {@code @RequestMapping} — the class-level route prefix on an htmx controller. */
    public static final ClassName REQUEST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "RequestMapping");

    /** {@code @GetMapping} — the list-and-form GET handler mapping. */
    public static final ClassName GET_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "GetMapping");

    /** {@code @PostMapping} — the create/update handler mapping. */
    public static final ClassName POST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "PostMapping");

    /** {@code @DeleteMapping} — the delete handler mapping. */
    public static final ClassName DELETE_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "DeleteMapping");

    /** {@code @PathVariable} — binds the id path segment. */
    public static final ClassName PATH_VARIABLE = ClassName.get(Packages.SPRING_WEB_BIND, "PathVariable");

    /** {@code @RequestParam} — binds a submitted form value. */
    public static final ClassName REQUEST_PARAM = ClassName.get(Packages.SPRING_WEB_BIND, "RequestParam");

    /** {@code Model} — the Spring MVC model an htmx handler populates. */
    public static final ClassName SPRING_MODEL = ClassName.get(Packages.SPRING_WEB_UI, "Model");

    /** {@code ClientTransport} — the neutral transport a client-bound accessor wraps. */
    public static final ClassName CLIENT_TRANSPORT = ClassName.get(Packages.CONTRACT_CLIENT, "ClientTransport");

    /** {@code ClientStreamTransport} — the neutral streaming transport a client-bound live feed uses. */
    public static final ClassName CLIENT_STREAM_TRANSPORT
        = ClassName.get(Packages.CONTRACT_CLIENT, "ClientStreamTransport");

    /** {@code ChangeFeedPort} — the in-process change feed a service-bound live view subscribes to. */
    public static final ClassName CHANGE_FEED_PORT = ClassName.get(Packages.CONTRACT_CHANGEFEED, "ChangeFeedPort");

    /** {@code TenantContext} — the current-tenant seam scoping a service-bound live view. */
    public static final ClassName TENANT_CONTEXT = ClassName.get(Packages.CONTRACT_TENANCY, "TenantContext");

    /** {@code ChangeFeedLiveFeed} — the service-bound live feed bridging the change feed to the view. */
    public static final ClassName CHANGE_FEED_LIVE_FEED = ClassName.get(Packages.CHANGEFEED, "ChangeFeedLiveFeed");

    /** {@code ObjectProvider} — Spring's lazy provider used to make the tenant seam optional. */
    public static final ClassName OBJECT_PROVIDER = ClassName.get(Packages.SPRING_BEANS_FACTORY, "ObjectProvider");

    /** {@code UiViewer} — who is looking at a generated view. */
    public static final ClassName UI_VIEWER = ClassName.get(Packages.CONTRACT_UI, "UiViewer");

    /** {@code UiViewerSource} — the seam a generated view learns its viewer through. */
    public static final ClassName UI_VIEWER_SOURCE = ClassName.get(Packages.CONTRACT_UI, "UiViewerSource");

    /** {@code UiOwnership} — the owned-row rule an owned entity's views follow. */
    public static final ClassName UI_OWNERSHIP = ClassName.get(Packages.CONTRACT_UI, "UiOwnership");

    /** {@code UiSharing} — the shared-role holder's choice between their own and a shared row. */
    public static final ClassName UI_SHARING = ClassName.get(Packages.CONTRACT_UI, "UiSharing");

    /** {@code HtmxOwnership} — builds the htmx form's sharing choice. */
    public static final ClassName HTMX_OWNERSHIP = ClassName.get(Packages.HTMX, "HtmxOwnership");

    /** {@code HtmxRestrictedWrites} — the htmx form's handling of fields only some roles may write. */
    public static final ClassName HTMX_RESTRICTED_WRITES = ClassName.get(Packages.HTMX, "HtmxRestrictedWrites");

    /** {@code Set} — the shared-roles literal's type. */
    public static final ClassName SET = ClassName.get(Packages.JAVA_UTIL, "Set");

    /** {@code FrontendAttachmentAccessor} — the neutral seam a screen adds a file to an attachment through. */
    public static final ClassName FRONTEND_ATTACHMENT_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendAttachmentAccessor");

    /** {@code UiAttachment} — one attachment a screen offers an upload for. */
    public static final ClassName UI_ATTACHMENT = ClassName.get(Packages.CONTRACT_UI, "UiAttachment");

    /** {@code UploadedFile} — the file a screen hands the attachment accessor. */
    public static final ClassName UPLOADED_FILE = ClassName.get(Packages.CONTRACT_FILE, "UploadedFile");

    /** {@code ClientFile} — the file the typed client uploads. */
    public static final ClassName CLIENT_FILE = ClassName.get(Packages.CONTRACT_CLIENT, "ClientFile");

    /** {@code AttachmentUploads} — the Vaadin form's uploads. */
    public static final ClassName ATTACHMENT_UPLOADS = ClassName.get(Packages.VAADIN, "AttachmentUploads");

    /** {@code FrontendChildrenAccessor} — the neutral seam an ordered-children editor reads and saves through. */
    public static final ClassName FRONTEND_CHILDREN_ACCESSOR
        = ClassName.get(Packages.CONTRACT_UI, "FrontendChildrenAccessor");

    /** {@code ParentWriteAccess} — asks a parent's service whether the caller may change the parent. */
    public static final ClassName PARENT_WRITE_ACCESS
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable", "ParentWriteAccess");

    /** {@code FrontendChildren} — the child-independent half of storing an ordered list of children. */
    public static final ClassName FRONTEND_CHILDREN = ClassName.get(Packages.CONTRACT_UI, "FrontendChildren");

    /** {@code FrontendChildWriter} — writes one child of an ordered list. */
    public static final ClassName FRONTEND_CHILD_WRITER = ClassName.get(Packages.CONTRACT_UI, "FrontendChildWriter");

    /** {@code UiChildField} — one input of an editor row. */
    public static final ClassName UI_CHILD_FIELD = ClassName.get(Packages.CONTRACT_UI, "UiChildField");

    /** {@code UiChildRow} — one row of an ordered-children editor. */
    public static final ClassName UI_CHILD_ROW = ClassName.get(Packages.CONTRACT_UI, "UiChildRow");

    /** {@code ChildrenEditor} — the Vaadin form's ordered-children editor. */
    public static final ClassName CHILDREN_EDITOR = ClassName.get(Packages.VAADIN, "ChildrenEditor");

    /** {@code Sort} — orders the children by their position. */
    public static final ClassName SORT = ClassName.get(Packages.CONTRACT_PAGINATION, "Sort");

    /** {@code Page} — one slice of the children. */
    public static final ClassName PAGE = ClassName.get(Packages.CONTRACT_PAGINATION, "Page");

    /** {@code HtmxChildren} — the htmx edit page's ordered-children editor support. */
    public static final ClassName HTMX_CHILDREN = ClassName.get(Packages.HTMX, "HtmxChildren");

    /** {@code HtmxChildrenSubmission} — what a posted ordered-children editor asks for. */
    public static final ClassName HTMX_CHILDREN_SUBMISSION = ClassName.get(Packages.HTMX, "HtmxChildrenSubmission");

    /** {@code MultipartFile} — the file part an htmx upload posts. */
    public static final ClassName MULTIPART_FILE = ClassName.get(Packages.SPRING_WEB_MULTIPART, "MultipartFile");

    /** {@code RedirectAttributes} — carries the name of the added file across the redirect. */
    public static final ClassName REDIRECT_ATTRIBUTES
        = ClassName.get(Packages.SPRING_WEB_SERVLET_MVC_SUPPORT, "RedirectAttributes");

    /** {@code UncheckedIOException} — wraps a failure to close an uploaded file's stream. */
    public static final ClassName UNCHECKED_IO_EXCEPTION = ClassName.get(UncheckedIOException.class);

    /** {@code IOException} — what closing an uploaded file's stream may throw. */
    public static final ClassName IO_EXCEPTION = ClassName.get(IOException.class);

    /** {@code @RestController} — the stereotype on the frontend-only app's rendition proxy. */
    public static final ClassName REST_CONTROLLER = ClassName.get(Packages.SPRING_WEB_BIND, "RestController");

    /** {@code ResponseEntity} — the proxy's streamed answer. */
    public static final ClassName RESPONSE_ENTITY = ClassName.get(Packages.SPRING_HTTP, "ResponseEntity");

    /** {@code HttpHeaders} — names the proxy's caching header. */
    public static final ClassName HTTP_HEADERS = ClassName.get(Packages.SPRING_HTTP, "HttpHeaders");

    /** {@code HttpStatus} — the statuses the proxy answers a refused read with. */
    public static final ClassName HTTP_STATUS = ClassName.get(Packages.SPRING_HTTP, "HttpStatus");

    /** {@code MediaType} — the content type the proxy passes through. */
    public static final ClassName MEDIA_TYPE = ClassName.get(Packages.SPRING_HTTP, "MediaType");

    /** {@code StreamingResponseBody} — streams the file from the backend to the browser. */
    public static final ClassName STREAMING_RESPONSE_BODY
        = ClassName.get(Packages.SPRING_MVC_ANNOTATION, "StreamingResponseBody");

    /** {@code ClientException} — what the typed client throws for a refused request. */
    public static final ClassName CLIENT_EXCEPTION = ClassName.get(Packages.CONTRACT_CLIENT, "ClientException");

    private FrontendClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to mirror
     * the {@link ClientClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer neutral UI-model contract package. */
        static final String CONTRACT_UI = "dev.daymor.ultimanexus.jvm.application.contract.ui";

        /** Application-layer neutral typed-client contract package (holds {@code ClientTransport}). */
        static final String CONTRACT_CLIENT = "dev.daymor.ultimanexus.jvm.application.contract.client";

        /** Application-layer neutral file contract package (holds {@code UploadedFile}). */
        static final String CONTRACT_FILE = "dev.daymor.ultimanexus.jvm.application.contract.file";

        /** Spring web multipart package (holds {@code MultipartFile}). */
        static final String SPRING_WEB_MULTIPART = "org.springframework.web.multipart";

        /** Spring MVC support package (holds {@code RedirectAttributes}). */
        static final String SPRING_WEB_SERVLET_MVC_SUPPORT = "org.springframework.web.servlet.mvc.support";

        /** Application-layer neutral change-feed contract package (holds {@code ChangeFeedPort}). */
        static final String CONTRACT_CHANGEFEED = "dev.daymor.ultimanexus.jvm.application.contract.changefeed";

        /** Application-layer neutral tenancy contract package (holds {@code TenantContext}). */
        static final String CONTRACT_TENANCY = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

        /** Application-layer neutral audit-history contract package. */
        static final String CONTRACT_HISTORY = "dev.daymor.ultimanexus.jvm.application.contract.history";

        /** Application-layer neutral pagination contract package (holds {@code PageRequest}). */
        static final String CONTRACT_PAGINATION = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

        /** The neutral filter-contract package. */
        static final String CONTRACT_FILTER = "dev.daymor.ultimanexus.jvm.application.contract.filter";

        /** Change-feed infrastructure package (holds {@code ChangeFeedLiveFeed}). */
        static final String CHANGEFEED = "dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed";

        /** Spring beans factory package (holds {@code ObjectProvider}). */
        static final String SPRING_BEANS_FACTORY = "org.springframework.beans.factory";

        /** Spring beans factory annotation package (holds {@code Value}). */
        static final String SPRING_FACTORY_ANNOTATION = "org.springframework.beans.factory.annotation";

        /** The reactive service-support package. */
        static final String WEBFLUX_SERVICE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service";

        /** Vaadin frontend infrastructure package. */
        static final String VAADIN = "dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin";

        /** htmx frontend infrastructure package. */
        static final String HTMX = "dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx";

        /** Vaadin component root package (holds {@code UI}). */
        static final String VAADIN_COMPONENT = "com.vaadin.flow.component";

        /** Vaadin router package (holds {@code Route}). */
        static final String VAADIN_ROUTER = "com.vaadin.flow.router";

        /** Spring stereotype package (holds {@code Controller}). */
        static final String SPRING_STEREOTYPE = "org.springframework.stereotype";

        /** Spring web bind annotation package (holds the mapping annotations). */
        static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

        /** Spring HTTP package (holds {@code ResponseEntity}, {@code HttpHeaders}). */
        static final String SPRING_HTTP = "org.springframework.http";

        /** Spring MVC annotation-support package (holds {@code StreamingResponseBody}). */
        static final String SPRING_MVC_ANNOTATION = "org.springframework.web.servlet.mvc.method.annotation";

        /** Spring web UI package (holds {@code Model}). */
        static final String SPRING_WEB_UI = "org.springframework.ui";

        /** JDK collections package (holds {@code List} and {@code Map}). */
        static final String JAVA_UTIL = "java.util";

        private Packages() {

            // Not instantiable
        }
    }
}
