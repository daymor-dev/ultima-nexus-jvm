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

package dev.daymor.ultimanexus.jvm.processor.common.tenancy;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link TenantScope} from the {@code @TenantScoped}
 * annotation on a generated type element.
 *
 * <p>
 * Returns {@link TenantScope#NONE} when the annotation is absent — the
 * single-tenant baseline. When present, the {@code strategy} member is
 * mapped onto {@link TenantStrategyKind} (defaulting to
 * {@link TenantStrategyKind#ROW_LEVEL} for an unrecognised value).
 * </p>
 *
 * {@snippet :
 * TenantScope scope = TenantScopeReader.read(typeElement);
 *
 * if (scope.emitsDiscriminatorColumn()) {
 *
 *     // backend emits its tenant-id field
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantScope
 * @see    dev.daymor.ultimanexus.jvm.annotation.TenantScoped
 * @since  0.9.0
 */
public final class TenantScopeReader {

    /** The {@code @TenantScoped} annotation FQN. */
    public static final String TENANT_SCOPED_FQN = "dev.daymor.ultimanexus.jvm.annotation.TenantScoped";

    /** The {@code @TenantScoped.strategy} attribute name. */
    private static final String STRATEGY_ATTR = "strategy";

    private TenantScopeReader() {

        // Not instantiable
    }

    /**
     * Reads the tenant scope from a language-neutral declaration.
     *
     * <p>
     * The input-language-independent peer of the element-based overload below;
     * both answer the same question from the same annotation.
     * </p>
     *
     * {@snippet :
     *
     * TenantScope scope = TenantScopeReader.read(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved {@link TenantScope} — never
     *                    {@code null}.
     */
    public static TenantScope read(final SourceType sourceType) {

        final Optional<SourceAnnotation> scoped = sourceType.annotation(TENANT_SCOPED_FQN);

        if (scoped.isEmpty()) {

            return TenantScope.NONE;
        }
        final String strategyName = scoped.get().enumValue(STRATEGY_ATTR).orElse("");
        return TenantScope.of(true, TenantStrategyKind.fromName(strategyName));
    }
}
