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

package dev.daymor.ultimanexus.jvm.application.contract.event;

/**
 * Vendor-neutral seam binding an inbound transport's configured principal into
 * the security context for the duration of one command.
 *
 * <p>
 * A command-line invocation or a broker message carries no signed-in user, so
 * the security context the ownership scope reads is empty and every write to an
 * owned entity would be refused, the principal's own rows included. The binder
 * installs the configured {@link InboundPrincipal} for the command and
 * restores the previous context when the returned scope closes, even on
 * failure, so a pooled consumer thread never carries one command's principal
 * into the next. Binding and releasing only swap the thread's context, so
 * neither is expected to fail. When the security runtime is present it contributes an
 * implementation; otherwise {@link #noop()} binds nothing.
 * </p>
 *
 * {@snippet :
 *
 * try (InboundTenantBinder.Scope ignored = binder.bind(new MessagingPrincipal("ledger", Set.of()))) {
 *
 *     service.save(model);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundPrincipal
 * @see    InboundTenantBinder#actingAs(InboundPrincipalBinder, InboundPrincipal)
 * @since  0.9.0
 */
@FunctionalInterface
public interface InboundPrincipalBinder {

    /**
     * Binds {@code principal} as the current thread's acting principal for the
     * returned scope's lifetime and restores the previous one on close.
     *
     * @param  principal the principal to act as, never {@code null}.
     * @return           the scope that restores the previous principal on
     *                   {@link InboundTenantBinder.Scope#close()}.
     */
    InboundTenantBinder.Scope bind(InboundPrincipal principal);

    /**
     * Returns a binder that binds nothing — the default when the security
     * runtime is absent.
     *
     * @return a no-op binder.
     */
    static InboundPrincipalBinder noop() {

        return principal -> InboundTenantBinder.Scope.NONE;
    }
}
