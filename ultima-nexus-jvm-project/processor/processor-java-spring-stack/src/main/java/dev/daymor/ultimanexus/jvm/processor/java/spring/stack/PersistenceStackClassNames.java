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
 * Centralised {@link ClassName} constants for the persistence-behavior contract
 * types emitted into generated persistence-policy binding beans.
 *
 * <p>
 * Mirrors the {@code SpringCliClassNames} convention: the binding generator
 * references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs, so the layering and
 * inline-FQN rules stay satisfied.
 * </p>
 *
 * {@snippet :
 * TypeSpec.classBuilder("OrderPersistencePolicyBinding")
 *     .addSuperinterface(PersistenceStackClassNames.PERSISTENCE_PORT_BINDING);
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective
 * @since  0.9.0
 */
@Internal
public final class PersistenceStackClassNames {

    /** Application-layer persistence contract package. */
    private static final String CONTRACT_PERSISTENCE = "dev.daymor.ultimanexus.jvm.application.contract.persistence";

    /**
     * {@code PersistencePortBinding} — the neutral bridge the generated binding
     * bean implements to link an output-port bean to its selected policy.
     */
    public static final ClassName PERSISTENCE_PORT_BINDING
        = ClassName.get(CONTRACT_PERSISTENCE, "PersistencePortBinding");

    private PersistenceStackClassNames() {

        // Not instantiable
    }
}
