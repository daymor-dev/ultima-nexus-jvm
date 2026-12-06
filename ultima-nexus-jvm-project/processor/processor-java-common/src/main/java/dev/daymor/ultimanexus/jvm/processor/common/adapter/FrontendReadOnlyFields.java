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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoFieldOverrideResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves which fields a generated form shows but does not let anyone edit, from {@code @DtoField(readOnly = true)}.
 *
 * {@snippet :
 *
 * FrontendViewModel view = FrontendViewModel.of(metadata, FrontendReadOnlyFields.of(sourceType));
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendViewModel
 * @since  0.9.0
 */
public final class FrontendReadOnlyFields {

    private FrontendReadOnlyFields() {

        // Not instantiable
    }

    /**
     * Resolves the read-only field names of a source type.
     *
     * @param  source the user-annotated source type
     * @return        the read-only field names, in declaration order; empty when none is read-only
     */
    public static Set<String> of(final SourceType source) {

        final Set<String> readOnly = new LinkedHashSet<>();

        for (final Map.Entry<String, DtoFieldOverride> entry: DtoFieldOverrideResolver.resolve(source).entrySet()) {

            if (entry.getValue().readOnly()) {

                readOnly.add(entry.getKey());
            }
        }
        return Collections.unmodifiableSet(readOnly);
    }
}
