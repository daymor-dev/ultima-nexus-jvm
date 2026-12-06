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

package dev.daymor.ultimanexus.jvm.processor.common.logging;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.LogLevel;

/**
 * Resolved per-entity logging policy read from the {@code @Logged}
 * annotation.
 *
 * <p>
 * Drives the low-cardinality tags the framework observation
 * convention attaches to every observation opened for the entity.
 * The handler reads these tags at runtime and resolves the effective
 * policy by overlaying the per-entity values onto the
 * application-wide runtime defaults: each annotation attribute that
 * was set wins over the matching {@code ultima-nexus.logging.*}
 * property; unset attributes fall through.
 * </p>
 *
 * {@snippet :
 * LoggedConfig config = LoggedConfigResolver.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     // convention attaches logged.* tags driven by `config`
 * }
 * }
 *
 * @param  enabled       whether {@code @Logged} is present on the
 *                       source entity. When {@code false} every
 *                       other field is meaningless and the
 *                       convention attaches no logging tags.
 * @param  level         the effective entry / exit level when
 *                       {@code attributes.levelSet()} is
 *                       {@code true}.
 * @param  attributes    the per-attribute resolved state and "user
 *                       explicitly set this" flags driving the
 *                       convention's tag emission.
 * @param  operations    the operation method names the handler emits
 *                       records for. Empty + {@link #operationsSet}
 *                       {@code == false} means "fall through to the
 *                       runtime property"; an empty list explicitly
 *                       set on the annotation is also represented
 *                       here.
 * @param  operationsSet whether the user explicitly set
 *                       {@code @Logged(operations = ...)} (even to
 *                       an empty list).
 * @author               Malcolm Rozé
 * @see                  LoggedConfigResolver
 * @see                  LoggedAttributes
 * @see                  dev.daymor.ultimanexus.jvm.annotation.Logged
 * @since                0.9.0
 */
public record LoggedConfig(
    boolean enabled, LogLevel level, LoggedAttributes attributes, Set<String> operations, boolean operationsSet) {

    /** Shared disabled instance — no {@code @Logged} present. */
    private static final LoggedConfig DISABLED
        = new LoggedConfig(false, LogLevel.DEBUG, LoggedAttributes.unset(), Set.of(), false);

    /**
     * Canonical constructor defensively copying the operations set
     * to an order-preserving immutable form.
     *
     * @param enabled       see record components.
     * @param level         see record components.
     * @param attributes    see record components.
     * @param operations    see record components.
     * @param operationsSet see record components.
     */
    public LoggedConfig {

        operations = Collections.unmodifiableSet(new LinkedHashSet<>(operations));
    }

    /**
     * Returns the shared disabled configuration used when the source
     * entity carries no {@code @Logged} annotation.
     *
     * {@snippet :
     *
     * LoggedConfig config = LoggedConfig.disabled();
     * }
     *
     * @return the disabled configuration.
     */
    public static LoggedConfig disabled() {

        return DISABLED;
    }

    /**
     * Convenience accessor: whether the user explicitly set
     * {@code @Logged(level = ...)}.
     *
     * @return whether {@link #level()} should override the runtime
     *         property.
     */
    public boolean levelSet() {

        return attributes.levelSet();
    }

    /**
     * Convenience accessor: the resolved arguments flag.
     *
     * @return whether to render arguments.
     */
    public boolean arguments() {

        return attributes.arguments();
    }

    /**
     * Convenience accessor: whether the user explicitly set
     * {@code @Logged(arguments = ...)}.
     *
     * @return whether {@link #arguments()} should override the
     *         runtime property.
     */
    public boolean argumentsSet() {

        return attributes.argumentsSet();
    }

    /**
     * Convenience accessor: the resolved entry flag.
     *
     * @return whether to emit entry records.
     */
    public boolean entry() {

        return attributes.entry();
    }

    /**
     * Convenience accessor: whether the user explicitly set
     * {@code @Logged(entry = ...)}.
     *
     * @return whether {@link #entry()} should override the runtime
     *         property.
     */
    public boolean entrySet() {

        return attributes.entrySet();
    }

    /**
     * Convenience accessor: the resolved exit flag.
     *
     * @return whether to emit exit records.
     */
    public boolean exit() {

        return attributes.exit();
    }

    /**
     * Convenience accessor: whether the user explicitly set
     * {@code @Logged(exit = ...)}.
     *
     * @return whether {@link #exit()} should override the runtime
     *         property.
     */
    public boolean exitSet() {

        return attributes.exitSet();
    }

    /**
     * Returns the explicit level when set, or {@code null} when the
     * user wants the runtime property to win. The convention only
     * attaches the {@code ultima-nexus.logging.level} tag when this
     * returns non-{@code null}.
     *
     * @return the explicit level, or {@code null}.
     */
    @Nullable
    public LogLevel explicitLevel() {

        if (attributes.levelSet()) {

            return level;
        }
        return null;
    }
}
