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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

/**
 * Marks framework bookkeeping that runs on behalf of no tenant, such as an outbox relay or a webhook drain.
 *
 * <p>
 * Off a request, no tenant is bound, and a store that confines rows to a tenant refuses to run without one. Some
 * framework work runs off a request yet reaches only the framework's own tables, never a tenant's rows; under JPA it
 * still opens a session, which Hibernate refuses to open without a tenant. Inside an entered scope such a session
 * opens under a reserved tenant that holds no row and that no caller may name: a tenant-scoped JPA read finds
 * nothing, and a Spring Data JDBC or jOOQ statement on a tenant-scoped table is still refused. Only framework
 * infrastructure enters it, around work that never reaches a tenant's rows; nothing a request carries can enter it.
 * </p>
 *
 * {@snippet :
 *
 * try (SystemWorkScope.Scope _ = systemWorkScope.enter()) {
 *
 *     outboxRelay.drain();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface SystemWorkScope {

    /**
     * Enters the scope on the current thread until the returned scope is closed.
     *
     * @return the scope to close when the work is done.
     */
    Scope enter();

    /**
     * Returns the scope of an application without the tenancy runtime, which has nothing to mark.
     *
     * {@snippet :
     *
     * SystemWorkScope scope = systemWorkScopes.getIfAvailable(SystemWorkScope::none);
     * }
     *
     * @return a scope whose entry does nothing.
     */
    static SystemWorkScope none() {

        return () -> Scope.NONE;
    }

    /**
     * An entered scope, left on {@link #close()}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    interface Scope extends AutoCloseable {

        /** The scope of {@link #none()}: nothing was entered. */
        Scope NONE = () -> {

            // nothing was entered
        };

        @Override
        void close();
    }
}
