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
 * Names the key under which the tenant travels in a propagated context, such as a reactive pipeline's.
 *
 * <p>
 * A reactive pipeline hops threads, so the thread-confined {@link TenantContext} alone cannot carry its tenant. The
 * tenant travels in the pipeline's own context under this key instead: the reactive tenant filter writes it there, a
 * background-job worker writes the tenant a job was enqueued under, and the context-propagation accessor restores it
 * into the {@link TenantContext} around each step, so every reader sees the same tenant whichever thread runs it.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Void> scoped = work.contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, "acme"));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantPropagation {

    /** The context key the tenant identifier is stored under. */
    public static final String CONTEXT_KEY = "ultima-nexus.tenant";

    private TenantPropagation() {

        // Not instantiable
    }
}
