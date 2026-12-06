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

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the inbound-resilience contract
 * types emitted into generated resilience binding beans.
 *
 * <p>
 * Mirrors the {@link PersistenceStackClassNames} convention: the binding
 * generator references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs, so the layering and
 * inline-FQN rules stay satisfied.
 * </p>
 *
 * {@snippet :
 * TypeSpec.classBuilder("OrderResilienceBinding")
 *     .addSuperinterface(ResilienceStackClassNames.RESILIENCE_OPERATION_BINDING);
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceDirective
 * @since  0.9.0
 */
@Internal
public final class ResilienceStackClassNames {

    /** Application-layer inbound-resilience contract package. */
    private static final String CONTRACT_RESILIENCE = "dev.daymor.ultimanexus.jvm.application.contract.resilience";

    /**
     * {@code ResilienceOperationBinding} — the neutral bridge the generated
     * binding bean implements to link a service bean to its selected policy.
     */
    public static final ClassName RESILIENCE_OPERATION_BINDING
        = ClassName.get(CONTRACT_RESILIENCE, "ResilienceOperationBinding");

    private ResilienceStackClassNames() {

        // Not instantiable
    }
}
