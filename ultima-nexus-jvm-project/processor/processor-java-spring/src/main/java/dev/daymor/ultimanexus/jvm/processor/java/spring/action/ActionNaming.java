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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Centralises the naming of every business-action generated artefact so
 * the use-case, input-adapter, command-record, controller-method, and
 * bridge-mapper generators agree on the same simple names.
 *
 * <p>
 * Names are derived from the entity simple name and the action's
 * capitalised method name — for an {@code Order.ship(...)} action:
 * {@code OrderShipCommand}, {@code OrderShipUseCase},
 * {@code OrderShipInputAdapter}, and the per-entity (action-shared)
 * {@code OrderActionMapper}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionNaming {

    /** Suffix of the generated command record. */
    private static final String COMMAND_SUFFIX = "Command";

    /** Suffix of the generated use-case bean. */
    private static final String USE_CASE_SUFFIX = "UseCase";

    /** Suffix of the generated action input-adapter bean. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Suffix of the per-entity action bridge mapper. */
    private static final String ACTION_MAPPER_SUFFIX = "ActionMapper";

    /** Suffix of the generated REST controller the action weaves into. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** The entity metadata whose package and names this naming derives from. */
    private final EntityMetadata metadata;

    /**
     * Creates a naming helper for the given entity.
     *
     * @param metadata the entity metadata.
     */
    public ActionNaming(final EntityMetadata metadata) {

        this.metadata = metadata;
    }

    /**
     * Returns the capitalised verb prefix for an action — the entity
     * simple name followed by the capitalised method name.
     *
     * @param  action the action.
     * @return        the {@code {Entity}{Verb}} prefix.
     */
    public String verbPrefix(final ActionDescriptor action) {

        return metadata.entitySimpleName() + NamingConventions.capitalize(action.methodName());
    }

    /**
     * Returns the generated command-record type for an action.
     *
     * @param  action the action.
     * @return        the {@code {Entity}{Verb}Command} class name.
     */
    public ClassName commandType(final ActionDescriptor action) {

        return ClassName.get(metadata.packageName(), verbPrefix(action) + COMMAND_SUFFIX);
    }

    /**
     * Returns the generated use-case bean type for an action.
     *
     * @param  action the action.
     * @return        the {@code {Entity}{Verb}UseCase} class name.
     */
    public ClassName useCaseType(final ActionDescriptor action) {

        return ClassName.get(metadata.packageName(), verbPrefix(action) + USE_CASE_SUFFIX);
    }

    /**
     * Returns the generated input-adapter bean type for an action.
     *
     * @param  action the action.
     * @return        the {@code {Entity}{Verb}InputAdapter} class name.
     */
    public ClassName inputAdapterType(final ActionDescriptor action) {

        return ClassName.get(metadata.packageName(), verbPrefix(action) + INPUT_ADAPTER_SUFFIX);
    }

    /**
     * Returns the per-entity action bridge-mapper type, shared by every
     * action on the entity.
     *
     * @return the {@code {Entity}ActionMapper} class name.
     */
    public ClassName actionMapperType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + ACTION_MAPPER_SUFFIX);
    }

    /**
     * Returns the generated REST controller type the entity's actions
     * weave into — used to build a {@code Location} URI for a static
     * factory's {@code 201 Created} response.
     *
     * @return the {@code {Entity}Controller} class name.
     */
    public ClassName controllerType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + CONTROLLER_SUFFIX);
    }
}
