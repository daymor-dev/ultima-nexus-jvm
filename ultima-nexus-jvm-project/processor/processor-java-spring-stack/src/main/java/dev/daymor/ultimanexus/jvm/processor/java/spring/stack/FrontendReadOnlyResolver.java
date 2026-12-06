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

import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendReadOnlyFields;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the read-only field names the generated frontend excludes from its
 * editable form.
 *
 * <p>
 * The stack strips the framework's {@code @DtoField} annotation
 * from the generated entity, so the read-only flag cannot be read back from the
 * propagated property annotations — it must be resolved from the original source
 * type. This resolver re-resolves that source type and delegates to the neutral
 * {@link FrontendReadOnlyFields#of(SourceType)}.
 * </p>
 *
 * {@snippet :
 *
 * Set<String> readOnly = FrontendReadOnlyResolver.resolve(metadata, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendReadOnlyResolver {

    private FrontendReadOnlyResolver() {

        // Not instantiable
    }

    /**
     * Resolves the entity's read-only field names, or an empty set when the source
     * type cannot be resolved.
     *
     * @param  metadata    the entity metadata
     * @param  environment the host compiler services, or {@code null}
     * @return             the read-only field names
     */
    static Set<String> resolve(final EntityMetadata metadata, final @Nullable SourceEnvironment environment) {

        if (environment == null) {

            return Set.of();
        }
        return environment.findType(metadata.sourceTypeName().canonicalName())
            .map(FrontendReadOnlyFields::of)
            .orElseGet(Set::of);
    }
}
