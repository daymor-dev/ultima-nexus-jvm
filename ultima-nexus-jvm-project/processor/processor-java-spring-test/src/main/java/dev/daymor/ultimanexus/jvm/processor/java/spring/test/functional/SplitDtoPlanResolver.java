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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoFieldOverrideResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@link SplitDtoPlan} for an entity — finds the first
 * server-owned, read-only field on a SPLIT (or SINGLE) DTO topology.
 *
 * <p>
 * A read-only field is one carrying {@code @DtoField(readOnly = true)}:
 * it lives on the response shape but not the request shape. The plan is
 * resolved only when the entity's request and response shapes are
 * physically distinct (a non-SAME topology); a SAME topology has no
 * request / response split, so the read-only-rejection contract does
 * not apply and the plan is {@code null}.
 * </p>
 *
 * {@snippet :
 *
 * SplitDtoPlan plan = SplitDtoPlanResolver.resolve(metadata, element);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SplitDtoPlanResolver {

    private SplitDtoPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the SPLIT-DTO seed recipe for the entity, returning
     * {@code null} when the topology is SAME or no read-only field is
     * declared.
     *
     * @param  metadata the resolved entity metadata
     * @param  element  the entity source element
     * @return          the resolved plan, or {@code null} when the suite
     *                  does not apply
     */
    public static @Nullable SplitDtoPlan resolve(final EntityMetadata metadata, final SourceType element) {

        if (metadata.naming().dtoTypology().isSame()) {

            return null;
        }
        final Map<String, DtoFieldOverride> overrides = DtoFieldOverrideResolver.resolve(element);

        for (final Map.Entry<String, DtoFieldOverride> entry: overrides.entrySet()) {

            if (entry.getValue().readOnly()) {

                return new SplitDtoPlan(entry.getKey());
            }
        }
        return null;
    }
}
