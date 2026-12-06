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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ChildrenCreatable;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ParentWithChildren;

/**
 * Drives the creation of a parent together with its children from a command
 * line.
 *
 * <p>
 * The command's JSON body names the parent and its children; the dispatcher
 * rebuilds it, binds the command's tenant, checks the parent and every child as a
 * create - restricted fields as the configured command-line principal, required
 * fields, constraints - and only then calls the use case, so a model refused by a
 * check stores nothing. The use case is the one a REST request drives: one
 * transaction, each child through its own service.
 * </p>
 *
 * {@snippet :
 *
 * var dispatcher = new CliChildrenCreationDispatcher<>(serializer, ShelfWithBooksCommand.class,
 *     (shelf, books) -> useCase.create(shelf, books), InboundTenantBinder.noop(), CommandWriteCheck.none(),
 *     CommandWriteCheck.none());
 *
 * dispatcher.onCreate("{\"shelf\":{\"name\":\"Reference\"},\"books\":[{\"title\":\"Dune\"}]}", null);
 * }
 *
 * @param  <R> The command type the body is rebuilt into.
 * @param  <P> The parent type.
 * @param  <C> The child type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public final class CliChildrenCreationDispatcher<R extends ParentWithChildren<P, C>, P, C> {

    /** The name of the JSON-body argument rejected when {@code null}. */
    private static final String BODY_ARG = "body";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** Deserializes the JSON body into the command. */
    private final BaseSerializer<String> serializer;

    /** The command type each body is deserialized into. */
    private final Class<R> commandClass;

    /** The use case storing the parent with its children. */
    private final ChildrenCreatable<P, C> useCase;

    /** Re-establishes the command's tenant for its duration. */
    private final InboundTenantBinder tenantBinder;

    /** Checks the parent as a create. */
    private final CommandWriteCheck<P> parentChecks;

    /** Checks each child as a create. */
    private final CommandWriteCheck<C> childChecks;

    /**
     * Creates a dispatcher.
     *
     * @param serializer   the JSON serializer rebuilding the command, never {@code null}.
     * @param commandClass the command type, never {@code null}.
     * @param useCase      the use case storing the parent with its children, never {@code null}.
     * @param tenantBinder the binder re-establishing the command's tenant, never {@code null}.
     * @param parentChecks the checks applied to the parent as a create, never {@code null}.
     * @param childChecks  the checks applied to each child as a create, never {@code null}.
     */
    public CliChildrenCreationDispatcher(
        final BaseSerializer<String> serializer, final Class<R> commandClass, final ChildrenCreatable<P, C> useCase,
        final InboundTenantBinder tenantBinder, final CommandWriteCheck<P> parentChecks,
        final CommandWriteCheck<C> childChecks) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
        this.commandClass = Objects.requireNonNull(commandClass, "commandClass");
        this.useCase = Objects.requireNonNull(useCase, "useCase");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
        this.parentChecks = Objects.requireNonNull(parentChecks, "parentChecks");
        this.childChecks = Objects.requireNonNull(childChecks, "childChecks");
    }

    /**
     * Rebuilds the command from the JSON body, checks the parent and every
     * child, and creates them together.
     *
     * @param body   the JSON request body, never {@code null}.
     * @param tenant the tenant to bind for the command, or {@code null} for none.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public void onCreate(final String body, final @Nullable String tenant) {

        Objects.requireNonNull(body, BODY_ARG);

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            final R command = serializer.deserialize(body, commandClass);

            if (command == null) {

                throw new IllegalArgumentException(
                    "Command-line body deserialized to null for " + commandClass.getSimpleName());
            }
            parentChecks.checkCreate(command.parent());
            command.children().forEach(childChecks::checkCreate);
            useCase.create(command.parent(), command.children());
        }
    }
}
