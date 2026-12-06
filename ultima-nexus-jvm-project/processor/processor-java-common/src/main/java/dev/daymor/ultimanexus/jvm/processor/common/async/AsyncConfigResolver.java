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

package dev.daymor.ultimanexus.jvm.processor.common.async;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@code @Async} annotation on a {@code @GenerateStack} type
 * into an {@link AsyncConfig}.
 *
 * <p>
 * An entity with no {@code @Async} annotation resolves to
 * {@link AsyncConfig#disabled()}. A present annotation with no listed
 * operations resolves to a configuration whose
 * {@link AsyncConfig#isAsync(AsyncOperation)} is {@code true} for every
 * eligible operation; listing operations narrows it. An unparseable mode
 * falls back to {@link AsyncMode#POLL}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncConfig
 * @since  0.9.0
 */
public final class AsyncConfigResolver {

    /** The fully-qualified name of the {@code @Async} annotation. */
    private static final String ASYNC_FQN = "dev.daymor.ultimanexus.jvm.annotation.Async";

    /** The {@code value} attribute carrying the operation list. */
    private static final String VALUE_ATTR = "value";

    /** The {@code mode} attribute carrying the response mode. */
    private static final String MODE_ATTR = "mode";

    private AsyncConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the async configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * AsyncConfig config = AsyncConfigResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved configuration — never {@code null}.
     */
    public static AsyncConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> async = sourceType.annotation(ASYNC_FQN);

        if (async.isEmpty()) {

            return AsyncConfig.disabled();
        }
        final SourceAnnotation annotation = async.get();
        final Set<AsyncOperation> selected = EnumSet.noneOf(AsyncOperation.class);

        for (final String name: annotation.enumArrayValue(VALUE_ATTR)) {

            selected.add(AsyncOperation.valueOf(name));
        }
        final AsyncMode mode = annotation.enumValue(MODE_ATTR).map(AsyncMode::valueOf).orElse(AsyncMode.POLL);
        return new AsyncConfig(true, selected, mode);
    }
}
