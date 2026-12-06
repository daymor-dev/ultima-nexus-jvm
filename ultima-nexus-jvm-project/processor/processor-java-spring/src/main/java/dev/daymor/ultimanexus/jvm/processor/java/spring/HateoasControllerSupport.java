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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.function.Consumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * Code-generation helper that wires the HATEOAS-aware controller
 * weave into the generated {@code {Entity}Controller}: the
 * constructor-injected {@code {Entity}LinkBuilder} +
 * {@code HateoasLinkContextResolver} dependencies, and the
 * per-surface handler overrides that wrap responses in
 * {@code EntityModel} / {@code PagedModel} /
 * {@code CursorPagedModel}.
 *
 * <p>
 * Each emitted override delegates to the inherited
 * {@code Mvc*.super.method(...)} default to preserve the existing
 * adapter pipeline (validation, conditional headers, status codes),
 * intercepts only the response body, and rewraps it in the
 * appropriate hypermedia model. There is no
 * {@code WebMvcLinkBuilder.linkTo(methodOn(...))} proxy — every
 * link is built by the per-entity builder via direct
 * {@code String} concatenation.
 * </p>
 *
 * <p>
 * Centralising the emission here keeps
 * {@link ControllerClassGenerator} focused on dispatch decisions
 * and not the mechanical wiring shape, mirroring
 * {@link OnTheFlyControllerSupport}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ControllerClassGenerator
 * @see    LinkBuilderGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class HateoasControllerSupport {

    /** Field / parameter name for the per-entity link-builder bean. */
    private static final String LINK_BUILDER_FIELD = "linkBuilder";

    /** Field / parameter name for the per-request URL prefix resolver bean. */
    private static final String RESOLVER_FIELD = "hateoasLinkContextResolver";

    /** Field / parameter name for the cursor token encoder bean — drives the find-all cursor wrap. */
    private static final String CURSOR_ENCODER_FIELD = "cursorEncoder";

    /** Field name of the injected Domain↔Dto mapper used to shape the response representation in non-SAME mode. */
    private static final String DTO_MAPPER_FIELD = "dtoMapper";

    /** Local-variable name caching the per-request URL prefix at the top of each override body. */
    private static final String PREFIX_VAR = "urlPrefix";

    /** Local-variable name holding the inherited adapter response. */
    private static final String RAW_RESPONSE_VAR = "raw";

    /** Local-variable name holding the unwrapped entity body. */
    private static final String ENTITY_VAR = "entity";

    /** Local-variable name holding the unwrapped page body. */
    private static final String PAGE_VAR = "page";

    /** Local-variable name holding the unwrapped cursor-page body. */
    private static final String CURSORED_VAR = "cursored";

    /** Local-variable name holding the wrapped {@code EntityModel} body. */
    private static final String ENTITY_MODEL_VAR = "entityModel";

    /** Local-variable name holding the {@code PagedModel} content list. */
    private static final String CONTENT_VAR = "content";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Pass-through statement template — returns the raw response unchanged when its body shape is unexpected. */
    private static final String RETURN_RAW = "return $N";

    /** Shared package name for {@link #LIST_CLASS_NAME} and {@link #ARRAY_LIST_CLASS_NAME}. */
    private static final String JAVA_UTIL = "java.util";

    /** Shared package name for {@link #PATH_VARIABLE}, {@link #REQUEST_BODY}, etc. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Shared package name for {@code MvcController*} writable interfaces. */
    private static final String MVC_WRITABLE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable";

    /** Parameter name for the {@code If-Match} request header (RFC 9110 §13.1.1). */
    private static final String IF_MATCH_PARAM = "ifMatch";

    /** Parameter name for the {@code If-Unmodified-Since} request header (RFC 9110 §13.1.4). */
    private static final String IF_UNMODIFIED_SINCE_PARAM = "ifUnmodifiedSince";

    /** {@code HttpHeaders} constant referenced for the {@code If-Match} header binding. */
    private static final String IF_MATCH_HEADER = "IF_MATCH";

    /** {@code HttpHeaders} constant referenced for the {@code If-Unmodified-Since} header binding. */
    private static final String IF_UNMODIFIED_SINCE_HEADER = "IF_UNMODIFIED_SINCE";

    /** Shared package name for HTTP-header constants ({@code HttpHeaders}). */
    private static final String SPRING_HTTP = "org.springframework.http";

    /** {@code java.util.List} class name reused across method emissions. */
    private static final ClassName LIST_CLASS_NAME = ClassName.get(JAVA_UTIL, "List");

    /** {@code java.util.ArrayList} class name reused across method emissions. */
    private static final ClassName ARRAY_LIST_CLASS_NAME = ClassName.get(JAVA_UTIL, "ArrayList");

    /** {@code byte[]} type used by the patch handler override's body parameter. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** {@code @PathVariable} annotation. */
    private static final ClassName PATH_VARIABLE = ClassName.get(SPRING_WEB_BIND, "PathVariable");

    /** {@code @RequestBody} annotation. */
    private static final ClassName REQUEST_BODY = ClassName.get(SPRING_WEB_BIND, "RequestBody");

    /** {@code @ModelAttribute} annotation. */
    private static final ClassName MODEL_ATTRIBUTE = ClassName.get(SPRING_WEB_BIND, "ModelAttribute");

    /** {@code @RequestHeader} annotation. */
    private static final ClassName REQUEST_HEADER = ClassName.get(SPRING_WEB_BIND, "RequestHeader");

    /** {@code HttpHeaders} class — used by patch override for conditional-request header constants. */
    private static final ClassName HTTP_HEADERS = ClassName.get(SPRING_HTTP, "HttpHeaders");

    /** {@code FindAllQuery} class. */
    private static final ClassName FIND_ALL_QUERY
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.pagination", "FindAllQuery");

    /** Annotation member {@code "required"} on {@code @RequestHeader}. */
    private static final String REQUIRED_MEMBER = "required";

    /** JavaPoet template for the body-unwrap line shared by every entity-wrapping override. */
    private static final String UNWRAP_BODY_TEMPLATE = "final $T $N = ($T) $N.getBody()";

    /** JavaPoet template for the prefix-resolution line shared by every override. */
    private static final String RESOLVE_PREFIX_TEMPLATE = "final $T $N = $N.currentRequestUrlPrefix()";

    /** JavaPoet template for the final response statement shared by every entity-wrapping override. */
    private static final String EMIT_WRAPPED_RESPONSE
        = "return $T.status($N.getStatusCode())" + ".headers($N.getHeaders()).body($N)";

    /** JavaPoet template for the {@code Mvc*.super.method(args)} delegation shared by every override. */
    private static final String DELEGATE_TO_SUPER = "final $T $N = $T.super.$N($L)";

    /** JavaPoet template for the body-shape {@code instanceof} branches used by the page-wrapping override. */
    private static final String BODY_INSTANCEOF_BRANCH = "if ($N.getBody() instanceof $T<?> $N)";

    /**
     * Name of the request-body parameter of the save and updateById overrides. It is {@code body} on every generated
     * write handler so a {@code @PreAuth} expression reads the request as {@code #body} whichever weave emits it.
     */
    private static final String BODY_ARG_NAME = "body";

    /** JavaPoet template for the page-bound {@code query} parameter argument list. */
    private static final String QUERY_ARG_NAME = "query";

    /** Affordance name prefix for the {@code PUT} (update) write operation. */
    private static final String UPDATE_PREFIX = "update";

    /** Affordance name prefix for the {@code PATCH} (partial-update) write operation. */
    private static final String PATCH_PREFIX = "patch";

    /** Affordance name prefix for the {@code DELETE} write operation. */
    private static final String DELETE_PREFIX = "delete";

    /** Local-variable name carrying the self link assembled for a row inside the paged-response loop. */
    private static final String ROW_SELF_LINK_VAR = "rowSelfLink";

    /** Local-variable name carrying the self link assembled for a single-entity response. */
    private static final String SELF_LINK_VAR = "selfLink";

    /** Local-variable name holding the cast domain row inside the offset-page loop. */
    private static final String ROW_VAR = "row";

    /**
     * Statement template for {@code <linkBuilder>.<sourceMethod>(<entityVar>, urlPrefix).entries().forEach(...)}.
     * Used by {@link #addLinkBag(MethodSpec.Builder, String, String)} to emit the {@code LinkBag} → model adapter
     * one-liner uniformly for both the contributed-links and relationship-links bags.
     */
    private static final String BAG_FOR_EACH_TEMPLATE
        = "$N.$N($N, $N).entries().forEach(linkEntry -> $N.add($T.of(" + "linkEntry.href(), linkEntry.relation())))";

    /**
     * {@code CodeBlock} fragment template (semicolon + newline appended by caller) — same iteration shape as
     * {@link #BAG_FOR_EACH_TEMPLATE} but emitted into a hand-written {@code CodeBlock} for the cursor row lambda.
     */
    private static final String CURSOR_BAG_FOR_EACH_FRAGMENT
        = "$N.$N(typedRow, $N).entries().forEach(linkEntry -> rowModel.add($T.of(linkEntry.href(), "
            + "linkEntry.relation())));\n";

    /** Method name on the generated {@code {Entity}LinkBuilder} — application-supplied {@code LinkContribution}s. */
    private static final String CONTRIBUTED_LINKS_METHOD = "contributedLinks";

    /** Method name on the generated {@code {Entity}LinkBuilder} — framework-derived relationship links. */
    private static final String RELATIONSHIP_LINKS_METHOD = "relationshipLinks";

    /** Builder method emitting one {@code _links.<event>} affordance per legal lifecycle transition. */
    private static final String TRANSITION_LINKS_METHOD = "transitionLinks";

    private HateoasControllerSupport() {

        // Not instantiable
    }

    /**
     * Convenience entry point for the controller generator —
     * delegates to {@link #addHandlerOverrides} when
     * {@code enabled}, no-ops otherwise. Centralises the gate so
     * the caller's cyclomatic complexity stays flat.
     *
     * @param builder       the controller builder.
     * @param metadata      the entity metadata.
     * @param ops           the resolved CRUD operation set.
     * @param filterEnabled whether the controller implements
     *                      {@code MvcControllerFindAllFiltered}
     *                      instead of {@code MvcControllerFindAll}.
     * @param enabled       whether the controller should weave
     *                      HATEOAS handler overrides.
     * @param asyncClaims   the write operations the async weave already
     *                      overrides, skipped here.
     */
    static void addHandlerOverridesIfEnabled(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final boolean filterEnabled, final boolean enabled, final WriteOverrideClaims asyncClaims) {

        if (enabled) {

            addHandlerOverrides(builder, metadata, ops, filterEnabled, asyncClaims);
        }
    }

    /**
     * Emits HATEOAS-aware overrides for every CRUD surface enabled
     * on the entity that has a body worth wrapping (find-by-id,
     * save, update-by-id, patch-by-id, find-all / find-all-filtered).
     * Surfaces with no body (delete, exists-by-id) or with a
     * structured non-entity envelope (count, aggregate, bulk) are
     * left to the inherited default.
     *
     * @param builder       the controller builder.
     * @param metadata      the entity metadata.
     * @param ops           the resolved CRUD operation set.
     * @param filterEnabled whether the controller implements
     *                      {@code MvcControllerFindAllFiltered}
     *                      instead of {@code MvcControllerFindAll}.
     * @param asyncClaims   the write operations the async weave already
     *                      overrides; an async {@code 202 Accepted} carries
     *                      no entity body to decorate, so the link-wrapping
     *                      override is skipped for those operations.
     */
    static void addHandlerOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final boolean filterEnabled, final WriteOverrideClaims asyncClaims) {

        final ClassName entityType = DomainTypes.domainOf(metadata);
        final SecurityConfig security = metadata.dtoContext().securityConfig();
        final boolean securityEnabled = security.enabled();

        if (ops.hasFindById()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(
                buildFindByIdOverride(metadata, metadata.boxedIdType(), ops, securityEnabled), security,
                SecurityControllerSupport.Operation.FIND_BY_ID));
        }
        addWriteHandlerOverrides(builder, metadata, ops, security, securityEnabled, asyncClaims);

        if (ops.hasFindAll()) {

            final MethodSpec base;
            final PageWrapContext context = new PageWrapContext(ops, filterEnabled, securityEnabled);

            if (filterEnabled) {

                base = buildFindAllFilteredOverride(entityType, metadata, context);
            } else {

                base = buildFindAllOverride(entityType, metadata, context);
            }
            builder.addMethod(SecurityControllerSupport.withPreAuthorize(base, security,
                SecurityControllerSupport.Operation.FIND_ALL));
        }
    }

    private static void addWriteHandlerOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final SecurityConfig security, final boolean securityEnabled, final WriteOverrideClaims asyncClaims) {

        final TypeName boxedId = metadata.boxedIdType();

        if (ops.exposesSave() && !asyncClaims.save()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(
                buildSaveOverride(metadata, ops, securityEnabled), security, SecurityControllerSupport.Operation.SAVE));
        }

        if (ops.hasUpdateById() && !asyncClaims.update()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(
                buildUpdateByIdOverride(metadata, boxedId, ops, securityEnabled), security,
                SecurityControllerSupport.Operation.UPDATE_BY_ID));
        }

        if (ops.hasPatchById() && !asyncClaims.patch()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(
                buildPatchByIdOverride(metadata, boxedId, ops, securityEnabled), security,
                SecurityControllerSupport.Operation.PATCH_BY_ID));
        }
        addDeleteOverride(builder, ops, security, boxedId, asyncClaims);
    }

    // A delete answers with no body, so there are no links to add: the override exists only to carry the
    // entity's delete expression, and is left out when there is none.
    private static void addDeleteOverride(
        final TypeSpec.Builder builder, final CrudOperationSet ops, final SecurityConfig security,
        final TypeName boxedId, final WriteOverrideClaims asyncClaims) {

        if (ops.hasDeleteById() && !asyncClaims.delete()) {

            SecurityControllerSupport.resolvePreAuthorize(security, SecurityControllerSupport.Operation.DELETE_BY_ID)
                .ifPresent(preAuthorize -> builder.addMethod(SecurityNonHateoasWeave.buildDeleteByIdOverride(boxedId)
                    .toBuilder()
                    .addAnnotation(preAuthorize)
                    .build()));
        }
    }

    private static MethodSpec buildFindByIdOverride(
        final EntityMetadata metadata, final TypeName boxedId, final CrudOperationSet ops,
        final boolean securityEnabled) {

        final ClassName entityType = DomainTypes.domainOf(metadata);
        final ClassName findByIdInterface = ClassName
            .get("dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable", "MvcControllerFindById");
        final ParameterizedTypeName entityModelOfResponse
            = ParameterizedTypeName.get(SpringHateoasClassNames.ENTITY_MODEL, DomainTypes.responseOf(metadata));
        final ParameterizedTypeName responseEntityWildcard = wildcardResponseEntity();

        final String methodName = "findById";
        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(responseEntityWildcard)
            .addParameter(idPathVariable(boxedId))
            .addParameter(optionalHeaderParameter("ifNoneMatch", "IF_NONE_MATCH"))
            .addParameter(optionalHeaderParameter("ifModifiedSince", "IF_MODIFIED_SINCE"))
            .addStatement(DELEGATE_TO_SUPER, responseEntityWildcard, RAW_RESPONSE_VAR, findByIdInterface, methodName,
                "id, ifNoneMatch, ifModifiedSince");
        addPassThroughGuards(method, entityType);
        method.addStatement(UNWRAP_BODY_TEMPLATE, entityType, ENTITY_VAR, entityType, RAW_RESPONSE_VAR)
            .addStatement(RESOLVE_PREFIX_TEMPLATE, String.class, PREFIX_VAR, RESOLVER_FIELD);
        emitSelfLinkWithAffordances(method, entityType, ops, securityEnabled);
        emitEntityModelWrap(method, metadata, entityModelOfResponse, ENTITY_VAR, SELF_LINK_VAR);
        addEditAndCollectionLinks(method, ENTITY_VAR, ENTITY_MODEL_VAR, ops, securityEnabled);
        addLinkBag(method, RELATIONSHIP_LINKS_METHOD, ENTITY_VAR);
        addLinkBag(method, CONTRIBUTED_LINKS_METHOD, ENTITY_VAR);
        addLinkBag(method, TRANSITION_LINKS_METHOD, ENTITY_VAR);
        method.addStatement(EMIT_WRAPPED_RESPONSE, SpringClassNames.RESPONSE_ENTITY, RAW_RESPONSE_VAR, RAW_RESPONSE_VAR,
            ENTITY_MODEL_VAR);
        return method.build();
    }

    private static MethodSpec buildSaveOverride(
        final EntityMetadata metadata, final CrudOperationSet ops, final boolean securityEnabled) {

        final ClassName saveInterface = ClassName.get(MVC_WRITABLE, "MvcControllerSave");
        final ParameterSpec body = RequestBodyValidation.createRequestBodyParameter(metadata,
            DomainTypes.requestOf(metadata), BODY_ARG_NAME);
        return buildBodyWrappingOverride(saveInterface, "save", metadata, builder -> builder.addParameter(body),
            BODY_ARG_NAME, ops, securityEnabled);
    }

    private static MethodSpec buildUpdateByIdOverride(
        final EntityMetadata metadata, final TypeName boxedId, final CrudOperationSet ops,
        final boolean securityEnabled) {

        final ClassName updateInterface = ClassName.get(MVC_WRITABLE, "MvcControllerUpdateById");
        return buildBodyWrappingOverride(updateInterface, "updateById", metadata, builder -> {

            builder.addParameter(idPathVariable(boxedId));
            builder.addParameter(
                RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata), BODY_ARG_NAME));
            builder.addParameter(optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH_HEADER));
            builder.addParameter(optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE_HEADER));
        }, "id, " + BODY_ARG_NAME + ", ifMatch, ifUnmodifiedSince", ops, securityEnabled);
    }

    private static MethodSpec buildPatchByIdOverride(
        final EntityMetadata metadata, final TypeName boxedId, final CrudOperationSet ops,
        final boolean securityEnabled) {

        final ClassName patchInterface = ClassName.get(MVC_WRITABLE, "MvcControllerPatchByIdMultiStrategy");
        return buildBodyWrappingOverride(patchInterface, "patchById", metadata, patchByIdParameters(boxedId),
            "id, body, contentType, ifMatch, ifUnmodifiedSince", ops, securityEnabled);
    }

    /**
     * Emits a {@code final EntityModel<Response> entityModel =
     * EntityModel.of(<body>).add(<selfLinkVar>)} statement, mapping
     * the in-scope domain variable to its wire response via the DTO
     * mapper in non-{@code SAME} mode.
     *
     * @param method                the override builder.
     * @param metadata              the entity metadata.
     * @param entityModelOfResponse the {@code EntityModel<Response>}
     *                              type for the local variable.
     * @param domainVar             the in-scope domain variable.
     * @param selfLinkVar           the self-link variable to attach.
     */
    private static void emitEntityModelWrap(
        final MethodSpec.Builder method, final EntityMetadata metadata,
        final ParameterizedTypeName entityModelOfResponse, final String domainVar, final String selfLinkVar) {

        method.addStatement(
            "final $T $N = $T.of(" + DomainTypes.responseBodyExpr(metadata, DTO_MAPPER_FIELD, domainVar) + ").add($N)",
            entityModelOfResponse, ENTITY_MODEL_VAR, SpringHateoasClassNames.ENTITY_MODEL, selfLinkVar);
    }

    private static Consumer<MethodSpec.Builder> patchByIdParameters(final TypeName boxedId) {

        return builder -> {

            builder.addParameter(idPathVariable(boxedId));
            builder.addParameter(
                ParameterSpec.builder(BYTE_ARRAY, BODY_ARG_NAME, Modifier.FINAL).addAnnotation(REQUEST_BODY).build());
            builder.addParameter(optionalHeaderParameter("contentType", "CONTENT_TYPE"));
            builder.addParameter(optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH_HEADER));
            builder.addParameter(optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE_HEADER));
        };
    }

    private static ParameterSpec optionalHeaderParameter(final String paramName, final String headerConstant) {

        return ParameterSpec.builder(String.class, paramName, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$T.$L", HTTP_HEADERS, headerConstant)
                .addMember(REQUIRED_MEMBER, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static ParameterSpec idPathVariable(final TypeName boxedId) {

        return ParameterSpec.builder(boxedId, "id", Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(PATH_VARIABLE).addMember(VALUE, "$S", "id").build())
            .build();
    }

    private static MethodSpec buildFindAllOverride(
        final ClassName entityType, final EntityMetadata metadata, final PageWrapContext context) {

        final ClassName findAllInterface = ClassName
            .get("dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination", "MvcControllerFindAll");
        return buildPageWrappingOverride(findAllInterface, "findAll", entityType,
            builder -> builder.addParameter(findAllQueryParameter(entityType)), QUERY_ARG_NAME, metadata, context);
    }

    private static MethodSpec buildFindAllFilteredOverride(
        final ClassName entityType, final EntityMetadata metadata, final PageWrapContext context) {

        final ClassName findAllFilteredInterface = ClassName
            .get("dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter", "MvcControllerFindAllFiltered");
        final ClassName filterRequest
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "FilterRequest");
        return buildPageWrappingOverride(findAllFilteredInterface, "findAllFiltered", entityType, builder -> {

            builder.addParameter(
                ParameterSpec.builder(filterRequest, "filter", Modifier.FINAL).addAnnotation(MODEL_ATTRIBUTE).build());
            builder.addParameter(findAllQueryParameter(entityType));
        }, "filter, " + QUERY_ARG_NAME, metadata, context);
    }

    private static ParameterSpec findAllQueryParameter(final ClassName entityType) {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(FIND_ALL_QUERY, entityType), QUERY_ARG_NAME, Modifier.FINAL)
            .build();
    }

    private static MethodSpec buildBodyWrappingOverride(
        final ClassName superInterface, final String methodName, final EntityMetadata metadata,
        final Consumer<MethodSpec.Builder> parameterAdder, final String superArgs, final CrudOperationSet ops,
        final boolean securityEnabled) {

        final ClassName entityType = DomainTypes.domainOf(metadata);
        final ParameterizedTypeName entityModelOfResponse
            = ParameterizedTypeName.get(SpringHateoasClassNames.ENTITY_MODEL, DomainTypes.responseOf(metadata));
        final ParameterizedTypeName responseEntityWildcard = wildcardResponseEntity();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(responseEntityWildcard);
        parameterAdder.accept(method);
        method.addStatement(DELEGATE_TO_SUPER, responseEntityWildcard, RAW_RESPONSE_VAR, superInterface, methodName,
            superArgs);
        addPassThroughGuards(method, entityType);
        method.addStatement(UNWRAP_BODY_TEMPLATE, entityType, ENTITY_VAR, entityType, RAW_RESPONSE_VAR)
            .addStatement(RESOLVE_PREFIX_TEMPLATE, String.class, PREFIX_VAR, RESOLVER_FIELD);
        emitSelfLinkWithAffordances(method, entityType, ops, securityEnabled);
        emitEntityModelWrap(method, metadata, entityModelOfResponse, ENTITY_VAR, SELF_LINK_VAR);
        addEditAndCollectionLinks(method, ENTITY_VAR, ENTITY_MODEL_VAR, ops, securityEnabled);
        addLinkBag(method, RELATIONSHIP_LINKS_METHOD, ENTITY_VAR);
        addLinkBag(method, CONTRIBUTED_LINKS_METHOD, ENTITY_VAR);
        addLinkBag(method, TRANSITION_LINKS_METHOD, ENTITY_VAR);
        method.addStatement(EMIT_WRAPPED_RESPONSE, SpringClassNames.RESPONSE_ENTITY, RAW_RESPONSE_VAR, RAW_RESPONSE_VAR,
            ENTITY_MODEL_VAR);
        return method.build();
    }

    private static MethodSpec buildPageWrappingOverride(
        final ClassName superInterface, final String methodName, final ClassName entityType,
        final Consumer<MethodSpec.Builder> parameterAdder, final String superArgs, final EntityMetadata metadata,
        final PageWrapContext context) {

        final ParameterizedTypeName responseEntityWildcard = wildcardResponseEntity();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(responseEntityWildcard);
        parameterAdder.accept(method);
        method.addStatement(DELEGATE_TO_SUPER, responseEntityWildcard, RAW_RESPONSE_VAR, superInterface, methodName,
            superArgs);
        method.beginControlFlow("if (!$N.getStatusCode().is2xxSuccessful())", RAW_RESPONSE_VAR)
            .addStatement(RETURN_RAW, RAW_RESPONSE_VAR)
            .endControlFlow();
        method.addStatement(RESOLVE_PREFIX_TEMPLATE, String.class, PREFIX_VAR, RESOLVER_FIELD);
        method.beginControlFlow(BODY_INSTANCEOF_BRANCH, RAW_RESPONSE_VAR, SpringHateoasClassNames.CURSORED_PAGE,
            CURSORED_VAR);
        addCursorBranch(method, entityType, metadata, context);
        method.endControlFlow();
        method.beginControlFlow(BODY_INSTANCEOF_BRANCH, RAW_RESPONSE_VAR, SpringClassNames.FRAMEWORK_PAGE, PAGE_VAR);
        addOffsetBranch(method, metadata, context);
        method.endControlFlow();
        method.addStatement(RETURN_RAW, RAW_RESPONSE_VAR);
        return method.build();
    }

    private static void addOffsetBranch(
        final MethodSpec.Builder method, final EntityMetadata metadata, final PageWrapContext context) {

        final CrudOperationSet ops = context.ops();
        final boolean filterEnabled = context.filterEnabled();
        final boolean securityEnabled = context.securityEnabled();
        final ClassName entityType = DomainTypes.domainOf(metadata);

        final ParameterizedTypeName entityModelOfResponse
            = ParameterizedTypeName.get(SpringHateoasClassNames.ENTITY_MODEL, DomainTypes.responseOf(metadata));
        final ParameterizedTypeName pagedModelOfEntityModel
            = ParameterizedTypeName.get(SpringHateoasClassNames.PAGED_MODEL, entityModelOfResponse);
        method.addStatement("final $T<$T> $N = new $T<>($N.numberOfElements())", LIST_CLASS_NAME, entityModelOfResponse,
            CONTENT_VAR, ARRAY_LIST_CLASS_NAME, PAGE_VAR);
        method.beginControlFlow("for (final $T rawRow : $N)", Object.class, PAGE_VAR);
        method.addStatement("final $T $N = ($T) rawRow", entityType, ROW_VAR, entityType);
        emitSelfLinkWithAffordances(method, entityType, ops, securityEnabled, ROW_VAR, ROW_SELF_LINK_VAR);
        emitEntityModelWrap(method, metadata, entityModelOfResponse, ROW_VAR, ROW_SELF_LINK_VAR);
        addLinkBag(method, RELATIONSHIP_LINKS_METHOD, ROW_VAR);
        addLinkBag(method, CONTRIBUTED_LINKS_METHOD, ROW_VAR);
        addLinkBag(method, TRANSITION_LINKS_METHOD, ROW_VAR);
        method.addStatement("$N.add($N)", CONTENT_VAR, ENTITY_MODEL_VAR);
        method.endControlFlow();
        method.addStatement("final long pageNumber = $N.pageRequest().page()", PAGE_VAR);
        method.addStatement("final long pageSize = $N.pageRequest().size()", PAGE_VAR);
        method.addStatement("final long totalElements = $N.hasTotals() ? $N.totalElements() : 0L", PAGE_VAR, PAGE_VAR);
        method.addStatement("final long totalPages = $N.hasTotals() ? $N.totalPages() : 0L", PAGE_VAR, PAGE_VAR);
        method.addStatement("final $T metadata = new $T(pageSize, pageNumber, totalElements, totalPages)",
            SpringHateoasClassNames.PAGED_MODEL_PAGE_METADATA, SpringHateoasClassNames.PAGED_MODEL_PAGE_METADATA);
        method.addStatement("final $T paged = $T.of($N, metadata)", pagedModelOfEntityModel,
            SpringHateoasClassNames.PAGED_MODEL, CONTENT_VAR);
        method.beginControlFlow(
            "for (final $T pageLink : $N.pageLinks($N, (int) pageNumber, (int) pageSize, (int) totalPages))",
            SpringHateoasClassNames.HATEOAS_LINK, LINK_BUILDER_FIELD, PREFIX_VAR);
        method.addStatement("paged.add(pageLink)");
        method.endControlFlow();
        addSearchLink(method, "paged", filterEnabled);
        method.addStatement("return $T.status($N.getStatusCode()).headers($N.getHeaders()).body(paged)",
            SpringClassNames.RESPONSE_ENTITY, RAW_RESPONSE_VAR, RAW_RESPONSE_VAR);
    }

    private static void addCursorBranch(
        final MethodSpec.Builder method, final ClassName entityType, final EntityMetadata metadata,
        final PageWrapContext context) {

        final CrudOperationSet ops = context.ops();
        final boolean filterEnabled = context.filterEnabled();
        final boolean securityEnabled = context.securityEnabled();

        final ParameterizedTypeName entityModelOfResponse
            = ParameterizedTypeName.get(SpringHateoasClassNames.ENTITY_MODEL, DomainTypes.responseOf(metadata));
        final ParameterizedTypeName cursorPagedModelOfEntityModel
            = ParameterizedTypeName.get(SpringHateoasClassNames.CURSOR_PAGED_MODEL, entityModelOfResponse);
        final String typedRowVar = "typedRow";
        final CodeBlock rowSelfLink
            = buildSelfLinkExpression(entityType, ops, securityEnabled, typedRowVar, ROW_SELF_LINK_VAR);
        method.addCode(CodeBlock.builder()
            .add("final $T cursorModel = $T.assemble($N, $N, $N, $S, null, row -> {\n", cursorPagedModelOfEntityModel,
                SpringHateoasClassNames.CURSOR_PAGED_MODEL_ASSEMBLER, CURSORED_VAR, CURSOR_ENCODER_FIELD, PREFIX_VAR,
                metadata.restPath())
            .indent()
            .add("final $T $N = ($T) row;\n", entityType, typedRowVar, entityType)
            .add("$L;\n", rowSelfLink)
            .add("final $T rowModel = $T.of("
                + DomainTypes.responseBodyExpr(metadata, DTO_MAPPER_FIELD, typedRowVar)
                + ").add(rowSelfLink);\n", entityModelOfResponse, SpringHateoasClassNames.ENTITY_MODEL)
            .add(CURSOR_BAG_FOR_EACH_FRAGMENT, LINK_BUILDER_FIELD, RELATIONSHIP_LINKS_METHOD, PREFIX_VAR,
                SpringHateoasClassNames.HATEOAS_LINK)
            .add(CURSOR_BAG_FOR_EACH_FRAGMENT, LINK_BUILDER_FIELD, CONTRIBUTED_LINKS_METHOD, PREFIX_VAR,
                SpringHateoasClassNames.HATEOAS_LINK)
            .add(CURSOR_BAG_FOR_EACH_FRAGMENT, LINK_BUILDER_FIELD, TRANSITION_LINKS_METHOD, PREFIX_VAR,
                SpringHateoasClassNames.HATEOAS_LINK)
            .add("return rowModel;\n")
            .unindent()
            .add("});\n")
            .build());
        addSearchLink(method, "cursorModel", filterEnabled);
        method.addStatement("return $T.status($N.getStatusCode()).headers($N.getHeaders()).body(cursorModel)",
            SpringClassNames.RESPONSE_ENTITY, RAW_RESPONSE_VAR, RAW_RESPONSE_VAR);
    }

    private static void addPassThroughGuards(final MethodSpec.Builder method, final ClassName entityType) {

        method
            .beginControlFlow("if (!$N.getStatusCode().is2xxSuccessful() || !($N.getBody() instanceof $T))",
                RAW_RESPONSE_VAR, RAW_RESPONSE_VAR, entityType)
            .addStatement(RETURN_RAW, RAW_RESPONSE_VAR)
            .endControlFlow();
    }

    /**
     * Adds a generated {@code {Entity}LinkBuilder} link-bag — either
     * the application-supplied {@code contributedLinks(...)} or the
     * framework-derived {@code relationshipLinks(...)} (which inflates
     * each {@link dev.daymor.ultimanexus.jvm.annotation.Relationship}
     * marked {@code hateoasLink = true} into a
     * {@code _links.<fieldName>} entry) — to the supplied
     * {@code EntityModel} variable. No-op (empty bag) when the bag has
     * no entries.
     *
     * @param method        the override method builder.
     * @param builderMethod the {@code {Entity}LinkBuilder} bag method
     *                      name ({@link #CONTRIBUTED_LINKS_METHOD} or
     *                      {@link #RELATIONSHIP_LINKS_METHOD}).
     * @param entityVar     the local variable holding the entity
     *                      instance.
     */
    private static
        void addLinkBag(final MethodSpec.Builder method, final String builderMethod, final String entityVar) {

        method.addStatement(BAG_FOR_EACH_TEMPLATE, LINK_BUILDER_FIELD, builderMethod, entityVar, PREFIX_VAR,
            ENTITY_MODEL_VAR, SpringHateoasClassNames.HATEOAS_LINK);
    }

    /**
     * Adds the IANA {@code edit} (when any write op exists) and
     * {@code collection} (always) link rels to the supplied
     * {@code EntityModel} variable. Called once per single-entity
     * wrap (findById / save / updateById / patchById) and once per
     * row of paged collections.
     *
     * <p>
     * When {@code securityEnabled} is {@code true} the {@code edit}
     * emission is gated behind the generated builder's
     * {@code canEdit()} helper so the link is suppressed for
     * principals lacking write or delete permission. Bare write
     * surfaces without {@code @Secured} keep the unconditional
     * emission.
     * </p>
     *
     * @param method          the override method builder.
     * @param entityVar       the local variable holding the entity instance whose id seeds the {@code edit} link.
     * @param modelVar        the local variable holding the {@code EntityModel} to attach the new rels to.
     * @param ops             the resolved CRUD operation set; controls whether {@code edit} is emitted.
     * @param securityEnabled whether {@code @Secured} is in play and the {@code edit} link should be
     *                        wrapped in a runtime {@code if (linkBuilder.canEdit())} guard.
     */
    private static void addEditAndCollectionLinks(
        final MethodSpec.Builder method, final String entityVar, final String modelVar, final CrudOperationSet ops,
        final boolean securityEnabled) {

        if (ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById()) {

            if (securityEnabled) {

                method.beginControlFlow("if ($N.canEdit())", LINK_BUILDER_FIELD);
            }
            method.addStatement("$N.add($N.editFor($N, $N.getId()))", modelVar, LINK_BUILDER_FIELD, PREFIX_VAR,
                entityVar);

            if (securityEnabled) {

                method.endControlFlow();
            }
        }
        method.addStatement("$N.add($N.collectionTemplate($N))", modelVar, LINK_BUILDER_FIELD, PREFIX_VAR);
    }

    /**
     * Adds the IANA {@code search} link rel to a paged-collection
     * model variable when the entity has the filter surface. The
     * link is a URI Template Level 3 form built at codegen time
     * from the entity's {@code FilterRequest} parameter list, so
     * HAL clients understand which query parameters they may send.
     *
     * @param method        the override method builder.
     * @param modelVar      the local variable holding the model
     *                      (a {@code PagedModel} or
     *                      {@code CursorPagedModel}) to attach the
     *                      rel to.
     * @param filterEnabled whether the controller surfaces the
     *                      filter parameters; when {@code false},
     *                      no link is emitted.
     */
    private static
        void addSearchLink(final MethodSpec.Builder method, final String modelVar, final boolean filterEnabled) {

        if (filterEnabled) {

            method.addStatement("$N.add($N.searchTemplate($N))", modelVar, LINK_BUILDER_FIELD, PREFIX_VAR);
        }
    }

    private static void emitSelfLinkWithAffordances(
        final MethodSpec.Builder method, final ClassName entityType, final CrudOperationSet ops,
        final boolean securityEnabled) {

        emitSelfLinkWithAffordances(method, entityType, ops, securityEnabled, ENTITY_VAR, SELF_LINK_VAR);
    }

    private static void emitSelfLinkWithAffordances(
        final MethodSpec.Builder method, final ClassName entityType, final CrudOperationSet ops,
        final boolean securityEnabled, final String entityVar, final String selfLinkVar) {

        method.addStatement(buildSelfLinkExpression(entityType, ops, securityEnabled, entityVar, selfLinkVar));
    }

    /**
     * Builds the self-link declaration. Three shapes:
     * <ul>
     * <li>No mutation operations: bare {@code selfFor(...)} link.</li>
     * <li>Mutation operations, no security: {@code Affordances.of(selfFor(...)).afford(PUT)...build().toLink()}
     * emitted unconditionally — current behaviour preserved byte-for-byte for unsecured entities.</li>
     * <li>Mutation operations, security enabled: ternary on {@code linkBuilder.canEdit()} — bare self-link
     * for principals who cannot edit, affordance-decorated link for those who can. HAL-FORMS clients
     * render mutation UI iff the principal is authorised.</li>
     * </ul>
     *
     * @param  entityType      the domain entity type used by {@code .withInput(...)} on each affordance.
     * @param  ops             the resolved CRUD operation set.
     * @param  securityEnabled whether {@code @Secured} is in play.
     * @param  entityVar       the local variable holding the entity instance.
     * @param  selfLinkVar     the name of the self-link variable being declared.
     * @return                 the single-statement {@link CodeBlock}.
     */
    private static CodeBlock buildSelfLinkExpression(
        final ClassName entityType, final CrudOperationSet ops, final boolean securityEnabled, final String entityVar,
        final String selfLinkVar) {

        final boolean hasMutation = ops.hasUpdateById() || ops.hasPatchById() || ops.hasDeleteById();

        if (!hasMutation) {

            return CodeBlock.of("final $T $N = $N.selfFor($N, $N.getId())", SpringHateoasClassNames.HATEOAS_LINK,
                selfLinkVar, LINK_BUILDER_FIELD, PREFIX_VAR, entityVar);
        }
        final CodeBlock.Builder affordanceBuilder = CodeBlock.builder()
            .add("$T.of($N.selfFor($N, $N.getId()))", SpringHateoasClassNames.AFFORDANCES, LINK_BUILDER_FIELD,
                PREFIX_VAR, entityVar);
        boolean firstAfforded = true;

        if (ops.hasUpdateById()) {

            appendAffordance(affordanceBuilder, "PUT", UPDATE_PREFIX, entityType, true, firstAfforded);
            firstAfforded = false;
        }

        if (ops.hasPatchById()) {

            appendAffordance(affordanceBuilder, "PATCH", PATCH_PREFIX, entityType, true, firstAfforded);
            firstAfforded = false;
        }

        if (ops.hasDeleteById()) {

            appendAffordance(affordanceBuilder, "DELETE", DELETE_PREFIX, entityType, false, firstAfforded);
        }
        affordanceBuilder.add(".build().toLink()");
        final CodeBlock affordanceLink = affordanceBuilder.build();

        if (securityEnabled) {

            return CodeBlock.of("final $T $N = $N.canEdit() ? $L : $N.selfFor($N, $N.getId())",
                SpringHateoasClassNames.HATEOAS_LINK, selfLinkVar, LINK_BUILDER_FIELD, affordanceLink,
                LINK_BUILDER_FIELD, PREFIX_VAR, entityVar);
        }
        return CodeBlock.of("final $T $N = $L", SpringHateoasClassNames.HATEOAS_LINK, selfLinkVar, affordanceLink);
    }

    private static void appendAffordance(
        final CodeBlock.Builder builder, final String httpMethod, final String namePrefix, final ClassName entityType,
        final boolean withInput, final boolean isFirst) {

        final String affordCall;

        if (isFirst) {

            affordCall = ".afford($T.$L)";
        } else {

            affordCall = ".andAfford($T.$L)";
        }
        builder.add(affordCall, SpringClassNames.HTTP_METHOD, httpMethod);

        if (withInput) {

            builder.add(".withInput($T.class)", entityType);
        }
        builder.add(".withName($S)", namePrefix + entityType.simpleName());
    }

    private static ParameterizedTypeName wildcardResponseEntity() {

        return ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }

    /**
     * Bundle of per-page-wrap settings — keeps {@link #buildPageWrappingOverride} below the framework's
     * 7-parameter ceiling (Checkstyle {@code ParameterNumber}).
     *
     * @param ops             the resolved CRUD operation set.
     * @param filterEnabled   whether the controller surfaces filter parameters (drives {@code search} rel emission).
     * @param securityEnabled whether {@code @Secured} is in play; when {@code true} the row + page self-link
     *                        and edit-link emissions are gated behind {@code linkBuilder.canEdit()}.
     */
    private record PageWrapContext(CrudOperationSet ops, boolean filterEnabled, boolean securityEnabled) {}
}
