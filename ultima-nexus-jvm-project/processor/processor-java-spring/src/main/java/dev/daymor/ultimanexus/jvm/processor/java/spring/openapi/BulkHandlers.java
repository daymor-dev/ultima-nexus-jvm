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

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiFunction;

import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;

/**
 * The bulk handlers {@link ControllerOpenApiWeave} decorates, in the order it weaves them.
 *
 * <p>
 * Each entry names the controller method an operation is served by, the operation kind whose response matrix it
 * takes, and builds the delegating override a controller that does not declare the method yet needs.
 * </p>
 *
 * {@snippet :
 *
 * BulkHandlers.Handler handler = BulkHandlers.ALL.get(BulkOperation.SAVE_ALL);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkHandlers {

    /** The handlers by the operation they serve. */
    static final Map<BulkOperation, Handler> ALL = handlers();

    private BulkHandlers() {

        // Not instantiable
    }

    private static Map<BulkOperation, Handler> handlers() {

        final Map<BulkOperation, Handler> handlers = new EnumMap<>(BulkOperation.class);
        handlers.put(BulkOperation.SAVE_ALL,
            new Handler("saveAll", OperationKind.SAVE_ALL, true, BulkMethodOverrides::saveAll));
        handlers.put(BulkOperation.UPDATE_ALL,
            new Handler("updateAll", OperationKind.UPDATE_ALL, true, BulkMethodOverrides::updateAll));
        handlers.put(BulkOperation.PATCH_ALL, new Handler("patchAll", OperationKind.PATCH_ALL, true,
            (metadata, stack) -> BulkMethodOverrides.patchAll(stack)));
        handlers.put(BulkOperation.DELETE_ALL_BY_ID,
            new Handler("deleteAllById", OperationKind.DELETE_ALL_BY_ID, true, BulkMethodOverrides::deleteAllById));
        handlers.put(BulkOperation.UPDATE_FILTERED,
            new Handler("updateAllFiltered", OperationKind.UPDATE_FILTERED, true, BulkMethodOverrides::updateFiltered));
        handlers.put(BulkOperation.PATCH_FILTERED,
            new Handler("patchAllFiltered", OperationKind.PATCH_FILTERED, true, BulkMethodOverrides::patchFiltered));
        handlers.put(BulkOperation.DELETE_FILTERED, new Handler("deleteAllFiltered", OperationKind.DELETE_FILTERED,
            false, BulkMethodOverrides::deleteFiltered));
        return handlers;
    }

    /**
     * One bulk handler.
     *
     * @param method        the handler's method name.
     * @param kind          the operation kind selecting the response matrix.
     * @param validatedBody whether the handler binds a validated body.
     * @param override      builds the delegating override for an entity on a stack.
     */
    record Handler(
        String method, OperationKind kind, boolean validatedBody,
        BiFunction<EntityMetadata, BulkStack, MethodSpec> override) {

    }
}
