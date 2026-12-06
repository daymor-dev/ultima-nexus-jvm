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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * The web stack a generated bulk controller runs on, which decides what its OpenAPI-annotated delegating
 * overrides return and which controller interface they delegate to.
 *
 * <p>
 * The blocking controllers answer {@code ResponseEntity<?>} and inherit from the {@code MvcController*}
 * interfaces of the blocking bulk module; the reactive ones answer {@code Mono<ResponseEntity<?>>} and inherit
 * from the {@code ReactiveController*} interfaces of the WebFlux bulk module. The parameters and the annotations
 * on them are the same on both, which is why one weave serves both.
 * </p>
 *
 * {@snippet :
 *
 * ClassName iface = BulkStack.REACTIVE.controller(BulkOperation.SAVE_ALL, false);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum BulkStack {

    /** The blocking Spring MVC stack. */
    MVC,

    /** The reactive Spring WebFlux stack. */
    REACTIVE;

    /** The package of the WebFlux bulk controller interfaces. */
    private static final String REACTIVE_BULK_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk";

    /** The project's reactive wrapper type. */
    private static final ClassName MONO = ClassName.get("reactor.core.publisher", "Mono");

    /** Spring's {@code ResponseEntity}. */
    private static final ClassName RESPONSE_ENTITY = ClassName.get("org.springframework.http", "ResponseEntity");

    /** The reactive controller name suffix shared by the filtered and the unfiltered delete. */
    private static final String DELETE_FILTERED_SUFFIX = "DeleteFiltered";

    /** The blocking controller interface of each operation. */
    private static final Map<BulkOperation, ClassName> MVC_CONTROLLERS = mvcControllers();

    /** The name suffix of the reactive controller interface of each operation. */
    private static final Map<BulkOperation, String> REACTIVE_SUFFIXES = reactiveSuffixes();

    /**
     * The type every bulk handler of this stack returns.
     *
     * @return {@code ResponseEntity<?>}, wrapped in a {@code Mono} on the reactive stack.
     */
    TypeName response() {

        final TypeName entity = ParameterizedTypeName.get(RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));

        if (this == REACTIVE) {

            return ParameterizedTypeName.get(MONO, entity);
        }
        return entity;
    }

    /**
     * The controller interface that declares the default handler of an operation on this stack.
     *
     * @param  operation one of the operations that has a handler.
     * @param  owned     whether the entity is row-owned, which gives the reactive bulk create its own variant.
     * @return           the interface the delegating override calls {@code super} on.
     */
    ClassName controller(final BulkOperation operation, final boolean owned) {

        if (this == REACTIVE) {

            if (owned && operation == BulkOperation.SAVE_ALL) {

                return ClassName.get(REACTIVE_BULK_PACKAGE, "ReactiveControllerSaveAllOwned");
            }
            return ClassName.get(REACTIVE_BULK_PACKAGE, "ReactiveController" + REACTIVE_SUFFIXES.get(operation));
        }
        return MVC_CONTROLLERS.get(operation);
    }

    private static Map<BulkOperation, ClassName> mvcControllers() {

        final Map<BulkOperation, ClassName> controllers = new EnumMap<>(BulkOperation.class);
        controllers.put(BulkOperation.SAVE_ALL, SpringClassNames.MVC_CONTROLLER_SAVE_ALL);
        controllers.put(BulkOperation.UPDATE_ALL, SpringClassNames.MVC_CONTROLLER_UPDATE_ALL);
        controllers.put(BulkOperation.PATCH_ALL, SpringClassNames.MVC_CONTROLLER_PATCH_ALL);
        controllers.put(BulkOperation.DELETE_ALL_BY_ID, SpringClassNames.MVC_CONTROLLER_DELETE_ALL_BY_ID);
        controllers.put(BulkOperation.UPDATE_FILTERED, SpringClassNames.MVC_CONTROLLER_UPDATE_FILTERED);
        controllers.put(BulkOperation.PATCH_FILTERED, SpringClassNames.MVC_CONTROLLER_PATCH_FILTERED);
        controllers.put(BulkOperation.DELETE_FILTERED, SpringClassNames.MVC_CONTROLLER_DELETE_FILTERED);
        controllers.put(BulkOperation.DELETE_ALL, SpringClassNames.MVC_CONTROLLER_DELETE_FILTERED);
        return controllers;
    }

    private static Map<BulkOperation, String> reactiveSuffixes() {

        final Map<BulkOperation, String> suffixes = new EnumMap<>(BulkOperation.class);
        suffixes.put(BulkOperation.SAVE_ALL, "SaveAll");
        suffixes.put(BulkOperation.UPDATE_ALL, "UpdateAll");
        suffixes.put(BulkOperation.PATCH_ALL, "PatchAll");
        suffixes.put(BulkOperation.DELETE_ALL_BY_ID, "DeleteAllById");
        suffixes.put(BulkOperation.UPDATE_FILTERED, "UpdateFiltered");
        suffixes.put(BulkOperation.PATCH_FILTERED, "PatchFiltered");
        suffixes.put(BulkOperation.DELETE_FILTERED, DELETE_FILTERED_SUFFIX);
        suffixes.put(BulkOperation.DELETE_ALL, DELETE_FILTERED_SUFFIX);
        return suffixes;
    }
}
