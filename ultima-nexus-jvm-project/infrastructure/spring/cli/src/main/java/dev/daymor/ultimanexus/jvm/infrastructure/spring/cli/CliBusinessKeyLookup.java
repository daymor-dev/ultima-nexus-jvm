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

import java.io.PrintWriter;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;

/**
 * Reads one row by its business key for a command-line command and prints it, the transport-neutral heart of the
 * {@code find-by-business-key} subcommand.
 *
 * <p>
 * The lookup goes through the same {@link InputPortFindByBusinessKey} the REST controller, the GraphQL resolver and the
 * gRPC service call, so the read is confined exactly as a read by id is: the generated command binds the configured
 * principal and the command's tenant for its duration, and a row of another owner, another tenant or a soft-deleted
 * one answers as an absent key does. The row is printed as one line of JSON in the shape a {@code save} body accepts,
 * through the application's serializer, so the output of a read can be fed back to a write.
 * </p>
 *
 * <p>
 * A key no visible row holds ends the command with {@link #NOT_FOUND_EXIT_CODE} and one line on the error stream that
 * does not say why, so a script can tell "no such row" from a failure without the answer confirming that a hidden row
 * exists.
 * </p>
 *
 * {@snippet :
 *
 * CliBusinessKeyLookup<String, CourierModel> lookup = new CliBusinessKeyLookup<>(serializer, service, tenantBinder);
 *
 * int exitCode = lookup.run("CR-1", null, out, err); // prints {"id":"...","reference":"CR-1"}
 * }
 *
 * @param  <K> the business-key value type: the property itself for a one-property key, the ordered map for a
 *             compound one.
 * @param  <M> the model type.
 * @author     Malcolm Rozé
 * @see        CliCommandDispatcher
 * @since      0.9.0
 */
public final class CliBusinessKeyLookup<K, M> {

    /** The exit code of a lookup that found no row the command may read. */
    public static final int NOT_FOUND_EXIT_CODE = 4;

    /** The exit code of a lookup that printed its row. */
    public static final int FOUND_EXIT_CODE = 0;

    /** The one line printed when no visible row holds the key, the same whatever hid the row. */
    static final String NOT_FOUND_MESSAGE = "No record holds that business key.";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** Serializes the found row. */
    private final BaseSerializer<String> serializer;

    /** The lookup the command drives. */
    private final InputPortFindByBusinessKey<K, M> port;

    /** Re-establishes the command's tenant and principal for its duration. */
    private final InboundTenantBinder tenantBinder;

    /**
     * Creates a lookup over an entity's find-by-business-key use case.
     *
     * @param serializer   the application's serializer, never {@code null}.
     * @param port         the lookup use case, never {@code null}.
     * @param tenantBinder the binder re-establishing the command's tenant and acting principal, never {@code null}.
     */
    public CliBusinessKeyLookup(
        final BaseSerializer<String> serializer, final InputPortFindByBusinessKey<K, M> port,
        final InboundTenantBinder tenantBinder) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
        this.port = Objects.requireNonNull(port, "port");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
    }

    /**
     * Reads the row holding the key and prints it.
     *
     * @param  businessKey the key: the property's value, or the ordered attribute-to-value map of a compound key.
     * @param  tenant      the tenant to bind for the command, or {@code null} for none.
     * @param  out         the stream the row is printed to.
     * @param  err         the stream the not-found line is printed to.
     * @return             {@link #FOUND_EXIT_CODE}, or {@link #NOT_FOUND_EXIT_CODE} when no visible row holds the
     *                     key.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public int run(final K businessKey, final @Nullable String tenant, final PrintWriter out, final PrintWriter err) {

        Objects.requireNonNull(businessKey, "businessKey");

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(tenant)) {

            out.println(serializer.serialize(port.findByBusinessKey(businessKey)));
            out.flush();
            return FOUND_EXIT_CODE;
        } catch (final NotFoundException absent) {

            err.println(NOT_FOUND_MESSAGE);
            err.flush();
            return NOT_FOUND_EXIT_CODE;
        }
    }
}
