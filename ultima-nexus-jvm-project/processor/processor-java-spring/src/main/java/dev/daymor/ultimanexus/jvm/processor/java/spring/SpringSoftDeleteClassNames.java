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

import com.squareup.javapoet.ClassName;

/**
 * Centralises the framework {@link ClassName} constants of the soft-delete
 * trash-and-restore surface a restorable entity's generated stack implements.
 *
 * <p>
 * Kept separate from {@link SpringClassNames} so that class stays under the
 * project's {@code FileLength} ceiling: these constants form one cohesive
 * feature — listing the soft-deleted rows and restoring them — across the
 * repository, output-port, service, input-adapter, input-port, and MVC layers.
 * </p>
 *
 * {@snippet :
 *
 * builder.addSuperinterface(SpringSoftDeleteClassNames.REPOSITORY_FIND_ALL_DELETED);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.DataClass", "PMD.LongVariable"
})
public final class SpringSoftDeleteClassNames {

    /** The Spring Data writable-repository package. */
    private static final String REPO_WR = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable";

    /** The writable output-port package. */
    private static final String OP_WR = "dev.daymor.ultimanexus.jvm.application.port.output.writable";

    /** The writable service package. */
    private static final String SVC_WR = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable";

    /** The writable input-adapter package. */
    private static final String IA_WR = "dev.daymor.ultimanexus.jvm.adapter.input.writable";

    /** The writable input-port package. */
    private static final String IP_WR = "dev.daymor.ultimanexus.jvm.application.port.input.writable";

    /** The writable MVC-controller package. */
    private static final String MVC_WR = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable";

    /** {@code RepositoryFindAllDeleted}. */
    public static final ClassName REPOSITORY_FIND_ALL_DELETED = ClassName.get(REPO_WR, "RepositoryFindAllDeleted");

    /** {@code OutputPortFindAllDeleted}. */
    public static final ClassName OUTPUT_PORT_FIND_ALL_DELETED = ClassName.get(OP_WR, "OutputPortFindAllDeleted");

    /** {@code ServiceFindAllDeleted}. */
    public static final ClassName SERVICE_FIND_ALL_DELETED = ClassName.get(SVC_WR, "ServiceFindAllDeleted");

    /** {@code InputAdapterFindAllDeleted}. */
    public static final ClassName INPUT_ADAPTER_FIND_ALL_DELETED = ClassName.get(IA_WR, "InputAdapterFindAllDeleted");

    /** {@code InputPortFindAllDeleted}. */
    public static final ClassName INPUT_PORT_FIND_ALL_DELETED = ClassName.get(IP_WR, "InputPortFindAllDeleted");

    /** {@code MvcControllerFindAllDeleted}. */
    public static final ClassName MVC_CONTROLLER_FIND_ALL_DELETED
        = ClassName.get(MVC_WR, "MvcControllerFindAllDeleted");

    private SpringSoftDeleteClassNames() {

        // Not instantiable
    }
}
