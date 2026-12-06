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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Logs one WARN for every deprecated alias an application actually sets.
 *
 * <p>
 * Use it from an {@link org.springframework.boot.EnvironmentPostProcessor} that takes a
 * {@link org.springframework.boot.logging.DeferredLogFactory} as constructor argument. Spring Boot injects the
 * factory and replays the deferred log once logging is configured, so the line appears in the application's own log
 * format instead of being lost to a logging system that does not exist yet.
 * </p>
 *
 * <p>
 * The warning is logged once per start. Each warned key is recorded in a marker property source on the
 * environment, so a post-processor that runs a second time over the same environment stays silent.
 * </p>
 *
 * {@snippet :
 * public MyPostProcessor(final DeferredLogFactory logFactory) {
 *     this.log = logFactory.getLog(MyPostProcessor.class);
 * }
 *
 * // in postProcessEnvironment:
 * DeprecatedAliases.warn(environment, log, List.of(new DeprecatedAlias("ultima-nexus.a.old", "ultima-nexus.a.new")));
 * }
 *
 * @author Malcolm Rozé
 * @see    DeprecatedAlias
 * @since  0.9.0
 */
public final class DeprecatedAliases {

    /** Name of the marker property source recording which aliases were already reported. */
    public static final String MARKER_SOURCE_NAME = "ultimaNexusDeprecatedAliasesWarned";

    /** Prefix of the marker keys; it keeps them outside the {@code ultima-nexus.} namespace. */
    private static final String MARKER_KEY_PREFIX = "warned:";

    private DeprecatedAliases() {

        // Static helper.
    }

    /**
     * Logs a WARN for each alias set in the environment and not reported before.
     *
     * @param  environment the environment to inspect, and to mark.
     * @param  log         where the warnings go.
     * @param  aliases     the deprecated aliases to look for.
     * @return             the aliases that were reported by this call.
     */
    public static List<DeprecatedAlias> warn(
        final ConfigurableEnvironment environment, final Log log, final List<DeprecatedAlias> aliases) {

        final Map<String, Object> reported = marker(environment);
        final List<DeprecatedAlias> warned = new ArrayList<>(aliases.size());

        for (final DeprecatedAlias alias: aliases) {

            if (environment.containsProperty(alias.oldKey())
                && reported.putIfAbsent(MARKER_KEY_PREFIX + alias.oldKey(), alias.newKey()) == null) {

                if (log.isWarnEnabled()) {

                    log.warn(alias.message());
                }
                warned.add(alias);
            }
        }

        return warned;
    }

    private static Map<String, Object> marker(final ConfigurableEnvironment environment) {

        if (environment.getPropertySources().get(MARKER_SOURCE_NAME) instanceof final MapPropertySource existing) {

            return existing.getSource();
        }
        final Map<String, Object> reported = new LinkedHashMap<>();
        environment.getPropertySources().addLast(new MapPropertySource(MARKER_SOURCE_NAME, reported));
        return reported;
    }
}
