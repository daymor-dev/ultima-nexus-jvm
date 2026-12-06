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

package dev.daymor.ultimanexus.jvm.processor.common.history;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@code @History} annotation on a {@code @GenerateStack}
 * type into a {@link HistoryConfig}.
 *
 * <p>
 * A type with no {@code @History} annotation resolves to
 * {@link HistoryConfig#disabled()} — it keeps no trail and publishes no
 * endpoints. A present annotation records full snapshots and publishes
 * the read endpoints unless it says otherwise.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HistoryConfig
 * @since  0.9.0
 */
public final class HistoryConfigResolver {

    /** The fully-qualified name of the {@code @History} annotation. */
    private static final String HISTORY_FQN = "dev.daymor.ultimanexus.jvm.annotation.History";

    /** The {@code strategy} attribute carrying the recording strategy. */
    private static final String STRATEGY_ATTR = "strategy";

    /** The {@code exposed} attribute carrying whether the read endpoints are published. */
    private static final String EXPOSED_ATTR = "exposed";

    /** The {@code readRoles} attribute carrying the roles that may read the trail. */
    private static final String READ_ROLES_ATTR = "readRoles";

    private HistoryConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the history configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * HistoryConfig config = HistoryConfigResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved configuration — never {@code null}.
     */
    public static HistoryConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> history = sourceType.annotation(HISTORY_FQN);

        if (history.isEmpty()) {

            return HistoryConfig.disabled();
        }
        final SourceAnnotation annotation = history.get();
        final HistoryStrategy strategy
            = annotation.enumValue(STRATEGY_ATTR).map(HistoryStrategy::valueOf).orElse(HistoryStrategy.SNAPSHOT);
        return new HistoryConfig(true, strategy, annotation.booleanValue(EXPOSED_ATTR).orElse(Boolean.TRUE),
            annotation.stringArrayValue(READ_ROLES_ATTR));
    }
}
