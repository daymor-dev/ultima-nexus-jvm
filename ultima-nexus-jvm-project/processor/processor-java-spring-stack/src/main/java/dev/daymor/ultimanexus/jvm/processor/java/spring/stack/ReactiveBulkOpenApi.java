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

import java.util.EnumSet;
import java.util.Set;

import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.BulkStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.ControllerOpenApiWeave;

/**
 * Documents the bulk handlers of a reactive controller in OpenAPI exactly as the blocking controller's are.
 *
 * <p>
 * The blocking generator weaves {@code @ApiResponses} (200 and 207 with the bulk result schema, the
 * problem-detail failures), {@code @Operation}, the security requirement and the idempotency parameter onto each
 * bulk handler. This does the same for the reactive controller through the same weave, passing only the
 * operations the controller really inherits a handler for, so a documented route always exists.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveBulkOpenApi.weave(builder, metadata, bulkConfig, apiSecurity, apiInfo);
 * }
 *
 * @author Malcolm Rozé
 * @see    ControllerOpenApiWeave#addBulkOpenApi
 * @since  0.9.0
 */
final class ReactiveBulkOpenApi {

    private ReactiveBulkOpenApi() {

        // Not instantiable
    }

    /**
     * Adds the OpenAPI annotations of every bulk handler the reactive controller serves.
     *
     * @param builder     the controller under construction.
     * @param metadata    the entity.
     * @param bulk        the resolved {@code @Bulk} block.
     * @param apiSecurity the application-wide security scheme.
     * @param apiInfo     the application-wide API information.
     */
    static void weave(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final BulkConfig bulk,
        final ApiSecurityConfig apiSecurity, final ApiInfoConfig apiInfo) {

        final Set<BulkOperation> served = servedOperations(metadata, bulk);

        if (served.isEmpty()) {

            return;
        }
        ControllerOpenApiWeave.addBulkOpenApi(builder, metadata, apiSecurity, apiInfo, served, BulkStack.REACTIVE);
    }

    /**
     * The bulk operations the reactive controller inherits a handler for.
     *
     * @param  metadata the entity.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          the served operations; the filtered writes are served when {@code @Bulk} lists them.
     */
    static Set<BulkOperation> servedOperations(final EntityMetadata metadata, final BulkConfig bulk) {

        final Set<BulkOperation> served = EnumSet.noneOf(BulkOperation.class);

        if (ReactiveBulkSaveAll.offered(metadata, bulk)) {

            served.add(BulkOperation.SAVE_ALL);
        }

        if (ReactiveBulkOperations.replaceOffered(metadata, bulk)) {

            served.add(BulkOperation.UPDATE_ALL);
        }

        if (ReactiveBulkOperations.patchOffered(metadata, bulk)) {

            served.add(BulkOperation.PATCH_ALL);
        }

        if (ReactiveBulkOperations.deleteOffered(metadata, bulk)) {

            served.add(BulkOperation.DELETE_ALL_BY_ID);
        }

        for (final BulkOperation filtered: EnumSet.of(BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED,
            BulkOperation.DELETE_FILTERED, BulkOperation.DELETE_ALL)) {

            if (bulk.operations().contains(filtered)) {

                served.add(filtered);
            }
        }
        return served;
    }
}
