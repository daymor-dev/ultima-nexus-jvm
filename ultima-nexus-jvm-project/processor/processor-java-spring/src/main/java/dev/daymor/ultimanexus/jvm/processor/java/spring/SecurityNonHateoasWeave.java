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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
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
 * Codegen helper that emits per-method {@code @PreAuthorize}
 * overrides on non-HATEOAS generated controllers when the resolved
 * {@link SecurityConfig} cannot be expressed by a single class-level
 * annotation.
 *
 * <p>
 * The class-level emission path
 * ({@link SecurityControllerSupport#addClassLevelPreAuthorize}) is
 * sufficient when every operation collapses to the same SpEL
 * expression — bare {@code @Secured} (every method →
 * {@code isAuthenticated()}) or a uniform role matrix (read / write /
 * delete role lists are identical). In those cases a single
 * class-level annotation propagates to every handler, and this weave
 * is a no-op.
 * </p>
 *
 * <p>
 * When the configuration carries per-operation precision — either a
 * non-empty {@code @PreAuth} slot on at least one operation, or a
 * non-uniform role matrix (read / write / delete differ) — Spring
 * needs a distinct {@code @PreAuthorize} on each individual handler.
 * Adding the annotation to the generated controller class without
 * also overriding the handler method does <strong>not</strong> work:
 * Spring routes the request straight to the framework's
 * super-interface {@code default} method, bypassing any class-level
 * annotation the override would have inherited. This weave therefore
 * emits a minimal delegating override per enabled operation:
 * </p>
 *
 * <pre>{@code
 *
 * @Override
 * @PreAuthorize("hasRole('ADMIN')")
 * public ResponseEntity<?> save(@Valid @RequestBody final FooRequest body) {
 *
 *     return MvcControllerSave.super.save(body);
 * }
 * }</pre>
 *
 * <p>
 * The override reproduces the parameter binding annotations exactly
 * ({@code @PathVariable}, {@code @RequestHeader(value = ...,
 * required = false)}, {@code @Valid @RequestBody} — or
 * {@code @Validated({groups}) @RequestBody} when the entity declares
 * validation groups — and {@code @ModelAttribute}),
 * which is the contract Spring uses to bind a method to a request.
 * The body delegates straight to the super-interface default —
 * preserving the framework's behaviour while letting the
 * {@code @PreAuthorize} fire before the delegation.
 * </p>
 *
 * <p>
 * This weave is intentionally skipped on HATEOAS-wrapped controllers
 * because {@link HateoasControllerSupport} already emits per-method
 * overrides with the {@code @PreAuthorize} attached via
 * {@link SecurityControllerSupport#withPreAuthorize}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SecurityControllerSupport
 * @since  0.9.0
 */
final class SecurityNonHateoasWeave {

    /** Shared {@code org.springframework.web.bind.annotation} package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Shared {@code MvcControllerXxx} writable package. */
    private static final String MVC_WRITABLE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable";

    /** Shared {@code MvcControllerXxx} readable package. */
    private static final String MVC_READABLE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable";

    /** Shared {@code MvcControllerXxx} pagination package. */
    private static final String MVC_PAGINATION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination";

    /** Shared {@code MvcControllerXxx} filter package. */
    private static final String MVC_FILTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter";

    /** Shared {@code org.springframework.http} package. */
    private static final String SPRING_HTTP = "org.springframework.http";

    /** Spring's {@code @PathVariable} annotation. */
    private static final ClassName PATH_VARIABLE = ClassName.get(SPRING_WEB_BIND, "PathVariable");

    /** Spring's {@code @RequestBody} annotation. */
    private static final ClassName REQUEST_BODY = ClassName.get(SPRING_WEB_BIND, "RequestBody");

    /** Spring's {@code @RequestHeader} annotation. */
    private static final ClassName REQUEST_HEADER = ClassName.get(SPRING_WEB_BIND, "RequestHeader");

    /** Spring's {@code @ModelAttribute} annotation. */
    private static final ClassName MODEL_ATTRIBUTE = ClassName.get(SPRING_WEB_BIND, "ModelAttribute");

    /** Spring's {@code HttpHeaders} constants holder. */
    private static final ClassName HTTP_HEADERS = ClassName.get(SPRING_HTTP, "HttpHeaders");

    /** {@code byte[]} type used for the patch-by-id body parameter. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** {@code @RequestHeader} / {@code @PathVariable} value member name. */
    private static final String VALUE = "value";

    /** {@code @RequestHeader} required member name. */
    private static final String REQUIRED_MEMBER = "required";

    /** Inbound write-side {@code If-Match} parameter name. */
    private static final String IF_MATCH_PARAM = "ifMatch";

    /** Inbound write-side {@code If-Unmodified-Since} parameter name. */
    private static final String IF_UNMODIFIED_SINCE_PARAM = "ifUnmodifiedSince";

    /** Inbound read-side {@code If-None-Match} parameter name. */
    private static final String IF_NONE_MATCH_PARAM = "ifNoneMatch";

    /** Inbound read-side {@code If-Modified-Since} parameter name. */
    private static final String IF_MODIFIED_SINCE_PARAM = "ifModifiedSince";

    /** Request-body parameter name reused across save / update / patch overrides. */
    private static final String BODY_PARAM = "body";

    /** Request-content-type header parameter name on multi-strategy patch. */
    private static final String CONTENT_TYPE_PARAM = "contentType";

    /** Find-all query-string parameter name. */
    private static final String QUERY_PARAM = "query";

    /** Filter-request parameter name on filtered list. */
    private static final String FILTER_PARAM = "filter";

    /** Path-variable id parameter name. */
    private static final String ID_PARAM = "id";

    /** Delegation statement template. */
    private static final String DELEGATE_TEMPLATE = "return $T.super.$N($L)";

    /** Method name on the find-by-id override. */
    private static final String FIND_BY_ID = "findById";

    /** Method name on the find-all override. */
    private static final String FIND_ALL = "findAll";

    /** Method name on the filtered find-all override. */
    private static final String FIND_ALL_FILTERED = "findAllFiltered";

    /** Method name on the patch-by-id override. */
    private static final String PATCH_BY_ID = "patchById";

    /** Method name on the delete-by-id override. */
    private static final String DELETE_BY_ID = "deleteById";

    /** Constant on {@link org.springframework.http.HttpHeaders} for {@code If-Match}. */
    private static final String IF_MATCH = "IF_MATCH";

    /** Constant on {@link org.springframework.http.HttpHeaders} for {@code If-Unmodified-Since}. */
    private static final String IF_UNMODIFIED_SINCE = "IF_UNMODIFIED_SINCE";

    private SecurityNonHateoasWeave() {

        // Not instantiable
    }

    /**
     * Returns {@code true} when the security configuration requires
     * per-method {@code @PreAuthorize} emission rather than a single
     * class-level annotation. Returns {@code false} for bare
     * {@code @Secured}, uniform role matrices, and disabled security.
     *
     * @param  config the resolved security config.
     * @return        whether per-method emission is needed.
     */
    static boolean needsPerMethodEmission(final SecurityConfig config) {

        return config.enabled() && config.preAuth().hasAnyExpression();
    }

    /**
     * Emits per-method delegating overrides carrying
     * {@code @PreAuthorize} on every enabled CRUD operation of a
     * non-HATEOAS controller. Skipped when the configuration is
     * class-level-expressible or when HATEOAS is enabled (the HATEOAS
     * weave already does this).
     *
     * @param builder        the controller builder.
     * @param metadata       the entity metadata.
     * @param ops            the resolved CRUD operation set.
     * @param filterEnabled  whether the controller implements
     *                       {@code MvcControllerFindAllFiltered}
     *                       instead of {@code MvcControllerFindAll}.
     * @param hateoasEnabled whether the entity is HATEOAS-wrapped.
     * @param asyncClaims    the write operations the async weave already
     *                       overrides (a {@code 202 Accepted} async override
     *                       carries its own {@code @PreAuthorize}, so this
     *                       weave skips them to avoid a duplicate handler).
     */
    static void addPerMethodOverridesIfNeeded(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final boolean filterEnabled, final boolean hateoasEnabled, final WriteOverrideClaims asyncClaims) {

        if (hateoasEnabled) {

            return;
        }
        final SecurityConfig config = metadata.dtoContext().securityConfig();

        if (!needsPerMethodEmission(config)) {

            return;
        }
        addReadOverrides(builder, metadata, ops, filterEnabled, config);
        addWriteOverrides(builder, metadata, ops, config, asyncClaims);
    }

    private static void addReadOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final boolean filterEnabled, final SecurityConfig config) {

        final TypeName boxedId = metadata.boxedIdType();

        if (ops.hasFindById()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(buildFindByIdOverride(boxedId), config,
                SecurityControllerSupport.Operation.FIND_BY_ID));
        }

        if (ops.hasFindAll()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(buildFindAllOverride(metadata, filterEnabled),
                config, SecurityControllerSupport.Operation.FIND_ALL));
        }
    }

    private static void addWriteOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final SecurityConfig config, final WriteOverrideClaims asyncClaims) {

        final TypeName boxedId = metadata.boxedIdType();

        if (ops.exposesSave() && !asyncClaims.save()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(WriteOverrideMethods.save(metadata), config,
                SecurityControllerSupport.Operation.SAVE));
        }

        if (ops.hasUpdateById() && !asyncClaims.update()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(WriteOverrideMethods.updateById(metadata),
                config, SecurityControllerSupport.Operation.UPDATE_BY_ID));
        }

        if (ops.hasPatchById() && !asyncClaims.patch()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(buildPatchByIdOverride(boxedId), config,
                SecurityControllerSupport.Operation.PATCH_BY_ID));
        }

        if (ops.hasDeleteById() && !asyncClaims.delete()) {

            builder.addMethod(SecurityControllerSupport.withPreAuthorize(buildDeleteByIdOverride(boxedId), config,
                SecurityControllerSupport.Operation.DELETE_BY_ID));
        }
    }

    private static MethodSpec buildFindByIdOverride(final TypeName boxedId) {

        final ClassName iface = ClassName.get(MVC_READABLE, "MvcControllerFindById");
        return MethodSpec.methodBuilder(FIND_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(wildcardResponseEntity())
            .addParameter(idPathVariable(boxedId))
            .addParameter(optionalHeaderParameter(IF_NONE_MATCH_PARAM, "IF_NONE_MATCH"))
            .addParameter(optionalHeaderParameter(IF_MODIFIED_SINCE_PARAM, "IF_MODIFIED_SINCE"))
            .addStatement(DELEGATE_TEMPLATE, iface, FIND_BY_ID, "id, ifNoneMatch, ifModifiedSince")
            .build();
    }

    private static MethodSpec buildPatchByIdOverride(final TypeName boxedId) {

        final ClassName iface = ClassName.get(MVC_WRITABLE, "MvcControllerPatchByIdMultiStrategy");
        return MethodSpec.methodBuilder(PATCH_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(wildcardResponseEntity())
            .addParameter(idPathVariable(boxedId))
            .addParameter(
                ParameterSpec.builder(BYTE_ARRAY, BODY_PARAM, Modifier.FINAL).addAnnotation(REQUEST_BODY).build())
            .addParameter(optionalHeaderParameter(CONTENT_TYPE_PARAM, "CONTENT_TYPE"))
            .addParameter(optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH))
            .addParameter(optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE))
            .addStatement(DELEGATE_TEMPLATE, iface, PATCH_BY_ID, "id, body, contentType, ifMatch, ifUnmodifiedSince")
            .build();
    }

    /**
     * Builds the {@code deleteById} override that only delegates to the
     * inherited handler, so a {@code @PreAuthorize} can be attached to it.
     *
     * @param  boxedId the boxed identifier type.
     * @return         the delegating override.
     */
    static MethodSpec buildDeleteByIdOverride(final TypeName boxedId) {

        final ClassName iface = ClassName.get(MVC_WRITABLE, "MvcControllerDeleteById");
        return MethodSpec.methodBuilder(DELETE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(wildcardResponseEntity())
            .addParameter(idPathVariable(boxedId))
            .addParameter(optionalHeaderParameter(IF_MATCH_PARAM, IF_MATCH))
            .addParameter(optionalHeaderParameter(IF_UNMODIFIED_SINCE_PARAM, IF_UNMODIFIED_SINCE))
            .addStatement(DELEGATE_TEMPLATE, iface, DELETE_BY_ID, "id, ifMatch, ifUnmodifiedSince")
            .build();
    }

    private static MethodSpec buildFindAllOverride(final EntityMetadata metadata, final boolean filterEnabled) {

        final ClassName entityType = DomainTypes.domainOf(metadata);
        final ParameterSpec queryParam
            = ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, entityType), QUERY_PARAM,
                    Modifier.FINAL)
                .build();

        if (filterEnabled) {

            final ClassName iface = ClassName.get(MVC_FILTER, "MvcControllerFindAllFiltered");
            final ClassName filterRequest
                = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "FilterRequest");
            final ParameterSpec filterParam = ParameterSpec.builder(filterRequest, FILTER_PARAM, Modifier.FINAL)
                .addAnnotation(MODEL_ATTRIBUTE)
                .build();
            return MethodSpec.methodBuilder(FIND_ALL_FILTERED)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(wildcardResponseEntity())
                .addParameter(filterParam)
                .addParameter(queryParam)
                .addStatement(DELEGATE_TEMPLATE, iface, FIND_ALL_FILTERED, "filter, query")
                .build();
        }
        final ClassName iface = ClassName.get(MVC_PAGINATION, "MvcControllerFindAll");
        return MethodSpec.methodBuilder(FIND_ALL)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(wildcardResponseEntity())
            .addParameter(queryParam)
            .addStatement(DELEGATE_TEMPLATE, iface, FIND_ALL, QUERY_PARAM)
            .build();
    }

    private static ParameterSpec idPathVariable(final TypeName boxedId) {

        return ParameterSpec.builder(boxedId, ID_PARAM, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(PATH_VARIABLE).addMember(VALUE, "$S", ID_PARAM).build())
            .build();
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

    private static ParameterizedTypeName wildcardResponseEntity() {

        return ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }
}
