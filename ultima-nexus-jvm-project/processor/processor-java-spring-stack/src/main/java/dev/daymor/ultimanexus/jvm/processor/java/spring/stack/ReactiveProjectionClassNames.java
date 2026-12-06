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

import com.squareup.javapoet.ClassName;

/**
 * Centralises the {@link ClassName} constants the {@link ReactiveProjectionStackGenerator} emits into generated
 * source.
 *
 * {@snippet :
 *
 * ClassName reader = ReactiveProjectionClassNames.READER;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveProjectionClassNames {

    /** The projected output-port package. */
    static final String OUTPUT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.port.output.projection";

    /** The projected input-port package. */
    static final String INPUT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.port.input.projection";

    /** The reactive controller package. */
    static final String CONTROLLER_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

    /** {@code ReactiveOutputPortFindByIdProjected}. */
    static final ClassName OUTPUT_FIND_BY_ID = ClassName.get(OUTPUT_PACKAGE, "ReactiveOutputPortFindByIdProjected");

    /** {@code ReactiveOutputPortFindAllProjected}. */
    static final ClassName OUTPUT_FIND_ALL = ClassName.get(OUTPUT_PACKAGE, "ReactiveOutputPortFindAllProjected");

    /** {@code ReactiveOutputPortFindAllFilteredProjected}. */
    static final ClassName OUTPUT_FIND_ALL_FILTERED
        = ClassName.get(OUTPUT_PACKAGE, "ReactiveOutputPortFindAllFilteredProjected");

    /** {@code ReactiveInputPortFindByIdProjected}. */
    static final ClassName INPUT_FIND_BY_ID = ClassName.get(INPUT_PACKAGE, "ReactiveInputPortFindByIdProjected");

    /** {@code ReactiveInputPortFindAllProjected}. */
    static final ClassName INPUT_FIND_ALL = ClassName.get(INPUT_PACKAGE, "ReactiveInputPortFindAllProjected");

    /** {@code ReactiveInputPortFindAllFilteredProjected}. */
    static final ClassName INPUT_FIND_ALL_FILTERED
        = ClassName.get(INPUT_PACKAGE, "ReactiveInputPortFindAllFilteredProjected");

    /** {@code ReactiveControllerFindByIdProjected}. */
    static final ClassName CONTROLLER_FIND_BY_ID
        = ClassName.get(CONTROLLER_PACKAGE, "ReactiveControllerFindByIdProjected");

    /** {@code ReactiveControllerFindAllProjected}. */
    static final ClassName CONTROLLER_FIND_ALL
        = ClassName.get(CONTROLLER_PACKAGE, "ReactiveControllerFindAllProjected");

    /** {@code ReactiveControllerFindAllFilteredProjected}. */
    static final ClassName CONTROLLER_FIND_ALL_FILTERED
        = ClassName.get(CONTROLLER_PACKAGE, "ReactiveControllerFindAllFilteredProjected");

    /** {@code R2dbcProjectionReader}. */
    static final ClassName READER
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc", "R2dbcProjectionReader");

    private ReactiveProjectionClassNames() {

        // Not instantiable
    }
}
