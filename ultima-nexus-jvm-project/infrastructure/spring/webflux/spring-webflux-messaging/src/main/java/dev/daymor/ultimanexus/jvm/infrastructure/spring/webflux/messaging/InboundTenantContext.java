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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;

/**
 * Carries the tenant of an inbound message in the context of the reactive pipeline that handles it.
 *
 * <p>
 * The tenant binder restores the message's tenant onto the thread that subscribes the command, but a reactive
 * command hops threads, and a store that confines tenant rows reads the tenant from the pipeline's context. Writing
 * it there makes every statement of the command run under the tenant that produced the message, on whichever thread
 * it runs; a message carrying no tenant leaves the context as it was, so the command runs with none and a
 * tenant-scoped store refuses it.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Void> scoped = work.contextWrite(InboundTenantContext.of(message.tenant()));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveInboundActing
 * @since  0.9.0
 */
final class InboundTenantContext {

    private InboundTenantContext() {

        // Not instantiable
    }

    /**
     * Returns the context update carrying the message's tenant.
     *
     * @param  tenant the tenant the message was produced under, {@code null} for none.
     * @return        the update, which removes any tenant an enclosing pipeline carried when the message names none.
     */
    static Function<Context, Context> of(final @Nullable String tenant) {

        if (tenant == null || tenant.isBlank()) {

            return context -> context.delete(TenantPropagation.CONTEXT_KEY);
        }
        return context -> context.put(TenantPropagation.CONTEXT_KEY, tenant);
    }
}
