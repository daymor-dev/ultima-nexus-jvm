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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;

/**
 * Code-generation helper that emits the entity-carrying
 * {@code *OutputAdapters()} pipelines on a generated
 * {@code {Entity}InputAdapter}.
 *
 * <p>
 * Every output adapter that returns the application-layer domain
 * object to the wire (find-by-id, save, update, patch, paged reads)
 * runs the same Domain → wire transform inside its
 * {@code Adaptable} pipeline. In {@code SAME} (NONE) mode the domain
 * object is the wire shape, so the pipeline is the plain
 * {@code ResponseEntityAdapter} envelope. In {@code SINGLE} /
 * {@code SPLIT} mode the pipeline composes the generated DTO mapper
 * ({@code toDto} / {@code toResponse}) before the envelope, so the
 * controller serialises the response record rather than the domain
 * object. Centralising the branch here keeps
 * {@code InputAdapterClassGenerator} under the method-count cap.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    InputAdapterClassGenerator
 * @since  0.9.0
 */
final class OutputAdapterEmitter {

    /** Source-literal for an emitted {@code null} value. */
    private static final String NULL_LITERAL = "null";

    /** Cache-control argument suffix injected after the body / freshness expressions. */
    private static final String CACHE_CONTROL_ARGS_SUFFIX = ", $LL, $T.$L))";

    /** Read-path no-store helper invocation prefix. */
    private static final String NO_STORE_READ_PREFIX = "return $T.from(entity -> $T.okWithNoStore(";

    /** JavaPoet return-ok statement for the identity (SAME-mode) envelope. */
    private static final String OK_RETURN = "return $T.ok()";

    /** Lambda parameter name carrying the domain object in emitted pipelines. */
    private static final String ENTITY_VAR = "entity";

    /** Path template for the {@code Location} URI of a created resource. */
    private static final String ID_PATH = "/{id}";

    /** The field name of the injected Domain↔Dto mapper. */
    private final String dtoMapperField;

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The wildcard {@code ResponseEntity} type used as STOP / OUT. */
    private final ParameterizedTypeName responseEntityWildcard;

    /**
     * Whether the entity carries a HATEOAS weave. When {@code true},
     * the generated controller override owns the Domain →
     * response-representation mapping while assembling links, so the
     * output adapters stay identity-on-domain even in {@code SINGLE} /
     * {@code SPLIT} mode and the mapping is performed by exactly one
     * layer.
     */
    private final boolean hateoasActive;

    /** Resolved HTTP {@code Cache-Control} emission plan for read endpoints. */
    private final CacheControlSpec cacheControl;

    /**
     * Creates a new output-adapter emitter with HTTP caching
     * disabled. Retained for tests + callers that have not yet
     * resolved a {@link CacheControlSpec}.
     *
     * @param metadata               the entity metadata.
     * @param responseEntityWildcard the wildcard {@code ResponseEntity}
     *                               type used as the pipeline STOP /
     *                               OUT binding.
     * @param dtoMapperField         the injected Domain↔Dto mapper
     *                               field name.
     * @param hateoasActive          whether the controller owns the
     *                               Domain → response mapping (HATEOAS
     *                               weave active); when {@code true}
     *                               the output adapters emit the plain
     *                               identity envelope.
     */
    OutputAdapterEmitter(
        final EntityMetadata metadata, final ParameterizedTypeName responseEntityWildcard, final String dtoMapperField,
        final boolean hateoasActive) {

        this(metadata, responseEntityWildcard, dtoMapperField, hateoasActive, CacheControlSpec.disabled());
    }

    /**
     * Creates a new output-adapter emitter.
     *
     * @param metadata               the entity metadata.
     * @param responseEntityWildcard the wildcard {@code ResponseEntity}
     *                               type used as the pipeline STOP /
     *                               OUT binding.
     * @param dtoMapperField         the injected Domain↔Dto mapper
     *                               field name.
     * @param hateoasActive          whether the controller owns the
     *                               Domain → response mapping (HATEOAS
     *                               weave active); when {@code true}
     *                               the output adapters emit the plain
     *                               identity envelope.
     * @param cacheControl           the resolved HTTP cache-control
     *                               emission plan; when
     *                               {@link CacheControlSpec#enabled()}
     *                               is {@code false} the read-path
     *                               output adapters emit the plain
     *                               {@code ResponseEntity.ok} envelope.
     */
    OutputAdapterEmitter(
        final EntityMetadata metadata, final ParameterizedTypeName responseEntityWildcard, final String dtoMapperField,
        final boolean hateoasActive, final CacheControlSpec cacheControl) {

        this.metadata = metadata;
        this.responseEntityWildcard = responseEntityWildcard;
        this.dtoMapperField = dtoMapperField;
        this.hateoasActive = hateoasActive;
        this.cacheControl = cacheControl;
    }

    /**
     * Returns the forward DTO-mapper method name to compose into the
     * output pipeline, or the empty string when the adapter should
     * emit the plain identity envelope — either because the typology
     * is {@code SAME} or because a HATEOAS weave owns the mapping.
     *
     * @return the forward mapper method name, or {@code ""}.
     */
    private String responseMapper() {

        if (hateoasActive) {

            return "";
        }
        return metadata.naming().dtoTypology().responseMapperMethod();
    }

    /**
     * Emits a read or write {@code *OutputAdapters()} pipeline that
     * wraps a single domain object in a {@code 200 OK} response,
     * honouring conditional-request headers and no-store semantics.
     *
     * @param  methodName    the generated accessor name.
     * @param  entityType    the domain type the pipeline consumes.
     * @param  writeResponse {@code true} for a mutation reply
     *                       (adds {@code Cache-Control: no-store}).
     * @return               the generated method.
     */
    MethodSpec singleOutputAdapter(final String methodName, final ClassName entityType, final boolean writeResponse) {

        // Conditional response headers are set off the response body, which only carries the @Version /
        // last-modified columns in SAME topology (body == entity). In a split DTO topology the conditional reply
        // is owned by the generated input-adapter override (ConditionalInputAdapterSupport), which reads the
        // freshness off a VersionSnapshot captured at the persistence boundary, so this pipeline stays plain.
        final boolean conditionalOnBody
            = (metadata.versioned() || metadata.auditable()) && metadata.naming().dtoTypology().isSame();

        if (conditionalOnBody) {

            return conditionalOutputAdapter(methodName, entityType, writeResponse);
        }
        return plainSingleOutputAdapter(methodName, entityType, writeResponse);
    }

    private MethodSpec plainSingleOutputAdapter(
        final String methodName, final ClassName entityType, final boolean writeResponse) {

        if (writeResponse) {

            return noStoreOutputAdapter(methodName, entityType);
        }

        if (cacheControl.enabled()) {

            return cachedSingleOutputAdapter(methodName, entityType);
        }
        final MethodSpec.Builder method = adapterBuilder(methodName, entityType);
        final String mapper = responseMapper();

        if (mapper.isEmpty()) {

            method.addStatement(OK_RETURN, SpringClassNames.RESPONSE_ENTITY_ADAPTER);
        } else {

            method.addStatement("return $T.from(entity -> $T.ok($N.$N(entity)))", SpringClassNames.ADAPTABLE,
                SpringClassNames.RESPONSE_ENTITY, dtoMapperField, mapper);
        }
        return method.build();
    }

    private MethodSpec cachedSingleOutputAdapter(final String methodName, final ClassName entityType) {

        final String mapper = responseMapper();
        final String bodyExpr = responseBodyExpr(mapper);

        if (cacheControl.suppressCaching()) {

            return adapterBuilder(methodName, entityType)
                .addStatement("return $T.from(entity -> $T.okReadNoStore(" + bodyExpr + "))",
                    SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CACHE_CONTROL_SUPPORT)
                .build();
        }
        return adapterBuilder(methodName, entityType)
            .addStatement("return $T.from(entity -> $T.okWithCacheControl(" + bodyExpr + CACHE_CONTROL_ARGS_SUFFIX,
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CACHE_CONTROL_SUPPORT,
                cacheControl.maxAgeSeconds(), SpringClassNames.CACHE_SCOPE, cacheControl.scopeConstantName())
            .build();
    }

    /**
     * Emits the {@code saveOutputAdapters()} pipeline that wraps the
     * saved domain object in a {@code 201 Created} response with a
     * {@code Location} header.
     *
     * @param  domainType     the domain type the pipeline consumes.
     * @param  controllerType the generated controller type used to
     *                        build the {@code Location} URI.
     * @return                the generated method.
     */
    MethodSpec saveOutputAdapter(final ClassName domainType, final ClassName controllerType) {

        final MethodSpec.Builder method = adapterBuilder("saveOutputAdapters", domainType);
        final String mapper = responseMapper();

        if (mapper.isEmpty()) {

            method.addStatement(
                "return $T.created(entity -> $T.fromController($T.class).path($S).buildAndExpand(entity.getId())"
                    + ".toUri())",
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.MVC_URI_COMPONENTS_BUILDER, controllerType,
                ID_PATH);
        } else {

            method.addStatement(
                "return $T.from(entity -> $T.created($T.fromController($T.class).path($S)"
                    + ".buildAndExpand(entity.getId()).toUri()).body($N.$N(entity)))",
                SpringClassNames.ADAPTABLE, SpringClassNames.RESPONSE_ENTITY,
                SpringClassNames.MVC_URI_COMPONENTS_BUILDER, controllerType, ID_PATH, dtoMapperField, mapper);
        }
        return method.build();
    }

    /**
     * Emits a paged {@code *OutputAdapters()} pipeline that wraps a
     * {@code Page} of domain objects in a {@code 200 OK} response,
     * mapping each element to its wire response in non-{@code SAME}
     * mode.
     *
     * @param  methodName the generated accessor name.
     * @param  pageType   the {@code Page<Domain>} type the pipeline
     *                    consumes.
     * @return            the generated method.
     */
    MethodSpec pageOutputAdapter(final String methodName, final ParameterizedTypeName pageType) {

        if (cacheControl.enabled()) {

            return cachedPageOutputAdapter(methodName, pageType);
        }
        final MethodSpec.Builder method = adapterBuilder(methodName, pageType);
        final String mapper = responseMapper();

        if (mapper.isEmpty()) {

            method.addStatement(OK_RETURN, SpringClassNames.RESPONSE_ENTITY_ADAPTER);
        } else {

            method.addStatement("return $T.from(page -> $T.ok(page.map($N::$N)))", SpringClassNames.ADAPTABLE,
                SpringClassNames.RESPONSE_ENTITY, dtoMapperField, mapper);
        }
        return method.build();
    }

    /**
     * Emits a {@code *OutputAdapters()} pipeline that wraps a plain
     * {@link java.util.List} of domain objects in a {@code 200 OK}
     * response, mapping each element to its response DTO when the
     * typology is not {@code SAME}. Used by the soft-delete trash view,
     * which returns an unpaginated list of deleted rows.
     *
     * @param  methodName the generated accessor name.
     * @param  listType   the {@code List<Model>} type the pipeline
     *                    consumes.
     * @return            the generated method.
     */
    MethodSpec listOutputAdapter(final String methodName, final ParameterizedTypeName listType) {

        final MethodSpec.Builder method = adapterBuilder(methodName, listType);
        final String mapper = responseMapper();

        if (mapper.isEmpty()) {

            method.addStatement("return $T.from(models -> $T.ok(models))", SpringClassNames.ADAPTABLE,
                SpringClassNames.RESPONSE_ENTITY);
        } else {

            method.addStatement("return $T.from(models -> $T.ok(models.stream().map($N::$N).toList()))",
                SpringClassNames.ADAPTABLE, SpringClassNames.RESPONSE_ENTITY, dtoMapperField, mapper);
        }
        return method.build();
    }

    private MethodSpec cachedPageOutputAdapter(final String methodName, final ParameterizedTypeName pageType) {

        final String mapper = responseMapper();
        final String bodyExpr;

        if (mapper.isEmpty()) {

            bodyExpr = "page";
        } else {

            bodyExpr = "page.map(" + dtoMapperField + "::" + mapper + ")";
        }

        if (cacheControl.suppressCaching()) {

            return adapterBuilder(methodName, pageType)
                .addStatement("return $T.from(page -> $T.okReadNoStore(" + bodyExpr + "))",
                    SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CACHE_CONTROL_SUPPORT)
                .build();
        }
        return adapterBuilder(methodName, pageType)
            .addStatement("return $T.from(page -> $T.okWithCacheControl(" + bodyExpr + CACHE_CONTROL_ARGS_SUFFIX,
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CACHE_CONTROL_SUPPORT,
                cacheControl.maxAgeSeconds(), SpringClassNames.CACHE_SCOPE, cacheControl.scopeConstantName())
            .build();
    }

    private MethodSpec.Builder adapterBuilder(final String methodName, final TypeName inputType) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, inputType, responseEntityWildcard,
                responseEntityWildcard));
    }

    private String responseBodyExpr(final String mapper) {

        if (mapper.isEmpty()) {

            return ENTITY_VAR;
        }
        return dtoMapperField + "." + mapper + "(" + ENTITY_VAR + ")";
    }

    private MethodSpec noStoreOutputAdapter(final String methodName, final ClassName entityType) {

        final String mapper = responseMapper();
        return adapterBuilder(methodName, entityType)
            .addStatement(NO_STORE_READ_PREFIX + responseBodyExpr(mapper) + ", null, null))",
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build();
    }

    private MethodSpec conditionalOutputAdapter(
        final String methodName, final ClassName entityType, final boolean writeResponse) {

        String versionExpr = NULL_LITERAL;

        if (metadata.versioned()) {

            versionExpr = "entity.getVersion()";
        }

        String lastModifiedExpr = NULL_LITERAL;

        if (metadata.auditable()) {

            lastModifiedExpr = "entity.getLastModifiedAt()";
        }

        if (writeResponse) {

            return conditionalWriteAdapter(methodName, entityType, versionExpr, lastModifiedExpr);
        }
        return conditionalReadAdapter(methodName, entityType, versionExpr, lastModifiedExpr);
    }

    private MethodSpec conditionalWriteAdapter(
        final String methodName, final ClassName entityType, final String versionExpr, final String lastModifiedExpr) {

        final String mapper = responseMapper();
        return adapterBuilder(methodName, entityType)
            .addStatement(
                NO_STORE_READ_PREFIX + responseBodyExpr(mapper) + ", " + versionExpr + ", " + lastModifiedExpr + "))",
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build();
    }

    private MethodSpec conditionalReadAdapter(
        final String methodName, final ClassName entityType, final String versionExpr, final String lastModifiedExpr) {

        final String mapper = responseMapper();
        final String bodyExpr = responseBodyExpr(mapper);

        if (cacheControl.enabled() && cacheControl.suppressCaching()) {

            return adapterBuilder(methodName, entityType)
                .addStatement(NO_STORE_READ_PREFIX + bodyExpr + ", " + versionExpr + ", " + lastModifiedExpr + "))",
                    SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
                .build();
        }

        if (cacheControl.enabled()) {

            return adapterBuilder(methodName, entityType)
                .addStatement(
                    "return $T.from(entity -> $T.okWithCache("
                        + bodyExpr
                        + ", "
                        + versionExpr
                        + ", "
                        + lastModifiedExpr
                        + CACHE_CONTROL_ARGS_SUFFIX,
                    SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CACHE_CONTROL_SUPPORT,
                    cacheControl.maxAgeSeconds(), SpringClassNames.CACHE_SCOPE, cacheControl.scopeConstantName())
                .build();
        }
        return adapterBuilder(methodName, entityType)
            .addStatement(
                "return $T.from(entity -> $T.okWith(" + bodyExpr + ", " + versionExpr + ", " + lastModifiedExpr + "))",
                SpringClassNames.RESPONSE_ENTITY_ADAPTER, SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build();
    }
}
