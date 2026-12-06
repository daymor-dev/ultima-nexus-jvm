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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;

/**
 * Processing-time context for code generation — the identity
 * method builder (framework-specific equals/hashCode/compareTo
 * shape), the processor's canonical name (for
 * {@code @Generated}), the package prefixes to exclude when
 * propagating annotations, and whether to emit package-private
 * setters on patchable scalar fields.
 *
 * <p>
 * {@code emitMutableScalars} is {@code true} only when the entity
 * is bridged through a mapper at the persistence boundary (a
 * generated DTO topology where the domain type differs from the
 * entity). In that mode the generated mapper's in-place
 * {@code @MappingTarget} patch method writes patchable scalars on
 * the managed Hibernate instance, which requires (package-private)
 * setters. In the default mode the entity stays getter-only and
 * the flag is {@code false}.
 * </p>
 *
 * {@snippet :
 *
 * ProcessingContext context
 *     = new ProcessingContext(new DefaultIdentityMethodBuilder(), "com.example.Processor", Set.of("lombok"), false);
 * }
 *
 * @param  identityMethodBuilder  the builder for identity
 *                                methods
 * @param  processorCanonicalName the canonical name of the
 *                                processor
 * @param  excludedPackages       annotation package prefixes
 *                                to exclude from propagation
 *                                (defensive copy)
 * @param  emitMutableScalars     whether to emit package-private
 *                                setters on patchable scalar
 *                                fields
 * @author                        Malcolm Rozé
 * @since                         0.9.0
 */
public record ProcessingContext(
    AbstractIdentityMethodBuilder identityMethodBuilder, String processorCanonicalName, Set<String> excludedPackages,
    boolean emitMutableScalars) {

    /**
     * Creates a processing context with a defensive copy of the
     * excluded-packages set.
     *
     * @param identityMethodBuilder  the identity method builder
     * @param processorCanonicalName the processor canonical name
     * @param excludedPackages       the excluded packages
     * @param emitMutableScalars     whether to emit setters on
     *                               patchable scalars
     */
    public ProcessingContext {

        excludedPackages = Set.copyOf(excludedPackages);
    }
}
