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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.ControllerOpenApiWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.CrudOpenApiWeave;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.DeprecatedApiAnnotationEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.IdempotentAnnotationEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.ReactiveCrudOverrides;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Weaves {@code @ApiMeta} and the OpenAPI status matrix into a generated reactive controller: the peer of what the
 * blocking controller carries, driven by the same entity declarations so the two stacks document one contract.
 *
 * <p>
 * It adds the class-level {@code @Tag} (the entity, or the first {@code @ApiMeta(tags)}) and the reactive
 * {@code @DeprecatedApi} marker, the native API version and {@code produces} on the class mapping, and on every
 * single-entity and bulk handler the {@code @ApiResponses} matrix, the {@code @Operation} summary and description,
 * the security requirement, the {@code Idempotency-Key} parameter and the {@code consumes} override.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveOpenApi {

    private ReactiveOpenApi() {

        // Not instantiable
    }

    /**
     * Builds the class mapping: the path, plus the native {@code version} and the {@code produces} override the
     * entity's {@code @ApiMeta} declares.
     *
     * @param  metadata the entity.
     * @return          the {@code @RequestMapping}.
     */
    static AnnotationSpec requestMapping(final EntityMetadata metadata) {

        return VersioningEmitter.controllerMapping(metadata.restPath(), metadata.apiMeta());
    }

    /**
     * Decorates the controller.
     *
     * @param builder     the controller under construction.
     * @param metadata    the entity.
     * @param bulk        the resolved {@code @Bulk} block.
     * @param surfaces    the surfaces and wire types the controller serves.
     * @param apiSecurity the application-wide security scheme.
     * @param apiInfo     the application-wide API information.
     */
    static void weave(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk, final Surfaces surfaces,
        final ApiSecurityConfig apiSecurity, final ApiInfoConfig apiInfo) {

        ControllerOpenApiWeave.addClassLevelOpenApi(builder, metadata, DeprecatedApiAnnotationEmitter.REACTIVE_MARKER);
        CrudOpenApiWeave.addCrudOpenApi(builder, metadata, apiSecurity, apiInfo,
            ReactiveCrudOverrides.handlers(metadata,
                new ReactiveCrudOverrides.Shape(surfaces.requestType(), surfaces.responseType(),
                    surfaces.filterEnabled(), surfaces.countEnabled(), surfaces.aggregateEnabled())),
            IdempotentAnnotationEmitter.reactive());
        ReactiveBulkOpenApi.weave(builder, metadata, bulk, apiSecurity, apiInfo);
    }

    /**
     * The surfaces and wire types the controller serves.
     *
     * @param requestType      the request body type of a write.
     * @param responseType     the response body type of a read or write.
     * @param filterEnabled    whether the page binds the typed filter record.
     * @param countEnabled     whether the filtered count is served.
     * @param aggregateEnabled whether the grouped aggregate is served.
     */
    record Surfaces(
        TypeName requestType, TypeName responseType, boolean filterEnabled, boolean countEnabled,
        boolean aggregateEnabled) {

    }
}
