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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Builds the {@code @RequestMapping} annotation that carries the
 * REST path plus the native Spring API-version constraint
 * ({@code @RequestMapping(version = "N")}) for a generated
 * controller class, and the per-method {@code consumes} override
 * for explicit {@code @ApiMeta.consumes} content types.
 *
 * <p>
 * Versioning is delegated to Spring's native API-version support:
 * the controller declares which version it serves through the
 * {@code version} attribute, and a single application-wide
 * {@code ApiVersionStrategy} (configured from
 * {@code @ApiInfo.versioning()}) resolves the version from the
 * request — path segment, header, query parameter, or media-type
 * parameter. Version 1 (the baseline) emits a plain
 * {@code @RequestMapping("/<restPath>")} with no {@code version}
 * attribute, so it matches every request and stays the un-versioned
 * shape.
 * </p>
 *
 * <p>
 * <b>Content types are independent of versioning</b>. The framework
 * emits {@code produces} / {@code consumes} only for an explicit
 * {@code @ApiMeta.produces} / {@code @ApiMeta.consumes} override.
 * {@code produces} stays at the controller-class level (response-only,
 * read-safe). {@code consumes} is emitted PER-METHOD on write handlers
 * only — Spring MVC's {@code @RequestMapping(consumes=...)} at class
 * level would reject every bodyless GET with {@code 415}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig.Versioning
 * @see    ApiMetaConfig.ContentTypes
 * @since  0.9.0
 */
@Internal
public final class VersioningEmitter {

    /** {@code @RequestMapping.value} attribute. */
    private static final String VALUE = "value";

    /** {@code @RequestMapping.version} attribute (Spring 7 native API versioning). */
    private static final String VERSION = "version";

    /** {@code @RequestMapping.produces} attribute. */
    private static final String PRODUCES = "produces";

    /** {@code @RequestMapping.consumes} attribute. */
    private static final String CONSUMES = "consumes";

    /** Sub-path of the by-id write handlers ({@code PUT}/{@code PATCH}/{@code DELETE} on a single resource). */
    private static final String ID_MAPPING_PATH = "/{id}";

    /** Sub-path of the bulk-envelope write handlers, matching the framework interface mappings. */
    private static final String BULK_MAPPING_PATH = "/${ultima-nexus.bulk.path-segment:bulk}";

    private VersioningEmitter() {

        // Not instantiable
    }

    /**
     * Builds the controller-class-level {@code @RequestMapping}
     * annotation for the supplied REST path and resolved versioning
     * block. Adds the native {@code version} attribute when the
     * entity opts in to a version greater than 1.
     *
     * @param  restPath the REST path (for example {@code "/companies"}).
     * @param  apiMeta  the resolved per-entity API metadata.
     * @return          the {@code @RequestMapping} annotation
     *                  carrying the path, an optional native
     *                  {@code version} constraint, and any explicit
     *                  {@code produces} override.
     */
    public static AnnotationSpec controllerMapping(final String restPath, final ApiMetaConfig apiMeta) {

        final AnnotationSpec.Builder builder
            = AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", restPath);

        if (apiMeta.enabled() && apiMeta.versioning().isVersioned()) {

            builder.addMember(VERSION, "$S", Integer.toString(apiMeta.versioning().version()));
        }
        applyProducesOverride(builder, apiMeta.contentTypes());
        return builder.build();
    }

    /**
     * Resolves the effective {@code consumes} media types for a
     * single write method on the generated controller. Returns the
     * explicit {@link ApiMetaConfig.ContentTypes#consumes()} list
     * when non-empty, otherwise an empty list (the parent
     * interface's {@code application/json} default stays in
     * effect). Versioning never contributes a {@code consumes}
     * value — Spring's media-type-parameter resolver negotiates the
     * version inside the standard {@code Accept} header parameter.
     *
     * @param  apiMeta the resolved per-entity API metadata.
     * @return         the explicit consumes list, possibly empty.
     */
    public static List<String> consumesFor(final ApiMetaConfig apiMeta) {

        if (!apiMeta.enabled()) {

            return List.of();
        }
        return apiMeta.contentTypes().consumes();
    }

    /**
     * Builds the per-method mapping {@link AnnotationSpec} (for
     * example {@code @PostMapping(consumes={...})}) that overrides
     * the parent interface's default {@code consumes} on a single
     * write handler. Returns {@code null} when no override is
     * required (parent-interface default stays in effect).
     *
     * @param  mappingType the per-method mapping annotation class
     *                     (e.g. {@code @PostMapping}).
     * @param  consumes    the effective consumes list returned by
     *                     {@link #consumesFor(ApiMetaConfig)}.
     * @param  paths       the handler sub-path(s) to preserve from the
     *                     interface default mapping (for example
     *                     {@code "/{id}"} on a by-id write); empty for
     *                     a root-mapped handler. Re-emitting the
     *                     mapping without these would silently drop the
     *                     path and break routing.
     * @return             the per-method mapping annotation, or
     *                     {@code null} when {@code consumes} is
     *                     empty.
     */
    public static @Nullable AnnotationSpec methodMapping(
        final ClassName mappingType, final List<String> consumes, final List<String> paths) {

        if (consumes.isEmpty()) {

            return null;
        }
        final AnnotationSpec.Builder builder = AnnotationSpec.builder(mappingType);

        if (!paths.isEmpty()) {

            builder.addMember(VALUE, pathArray(paths));
        }
        return builder.addMember(CONSUMES, mediaTypeArray(consumes)).build();
    }

    /**
     * Returns the handler sub-path(s) to preserve when re-emitting a
     * write handler's mapping with a {@code consumes} override, keyed
     * by {@link OperationKind}. Mirrors the framework interface
     * mappings so the re-emitted concrete annotation routes to the
     * same path the inherited default did.
     *
     * @param  kind the write operation being re-mapped.
     * @return      the sub-path(s); empty for a root-mapped handler.
     */
    @SuppressWarnings("PMD.CyclomaticComplexity")
    public static List<String> pathsFor(final OperationKind kind) {

        return switch (kind) {

            case SAVE -> List.of();
            case UPDATE, PATCH -> List.of(ID_MAPPING_PATH);
            case SAVE_ALL, UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID -> List.of(BULK_MAPPING_PATH);
            case UPDATE_FILTERED, PATCH_FILTERED, DELETE_FILTERED -> List.of("", "/");
            default -> throw new IllegalStateException("No method-mapping path for non-body kind: " + kind);
        };
    }

    private static CodeBlock pathArray(final List<String> paths) {

        final CodeBlock.Builder block = CodeBlock.builder().add("{");

        for (int i = 0; i < paths.size(); i++) {

            if (i > 0) {

                block.add(", ");
            }
            block.add("$S", paths.get(i));
        }
        return block.add("}").build();
    }

    private static void applyProducesOverride(
        final AnnotationSpec.Builder builder, final ApiMetaConfig.ContentTypes contentTypes) {

        final List<String> produces = contentTypes.produces();

        if (produces.isEmpty()) {

            return;
        }
        builder.addMember(PRODUCES, mediaTypeArray(produces));
    }

    private static CodeBlock mediaTypeArray(final List<String> mediaTypes) {

        final CodeBlock.Builder block = CodeBlock.builder().add("{");

        for (int i = 0; i < mediaTypes.size(); i++) {

            if (i > 0) {

                block.add(", ");
            }
            block.add("$S", mediaTypes.get(i));
        }
        return block.add("}").build();
    }
}
