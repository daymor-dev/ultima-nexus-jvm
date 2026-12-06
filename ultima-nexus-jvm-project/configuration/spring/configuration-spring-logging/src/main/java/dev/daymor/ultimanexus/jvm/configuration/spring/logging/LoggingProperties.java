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

package dev.daymor.ultimanexus.jvm.configuration.spring.logging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.annotation.LogLevel;

/**
 * Runtime defaults for the framework's logging observation handler,
 * bound from the {@code ultima-nexus.logging.*} property tree.
 *
 * <p>
 * Every property here is overridden on a per-entity basis when the
 * entity carries the framework's {@code @Logged} annotation: the
 * annotation attribute that was explicitly set takes precedence over
 * the matching property, attributes left at the annotation default
 * fall through to these properties, and entities without {@code @Logged}
 * use these properties uniformly. The handler reads the property
 * value from this record at observation time and consults the
 * matching low-cardinality tag (set by the framework observation
 * convention from the annotation) to decide whether the annotation
 * wins for that observation.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * # ultima-nexus.logging.enabled = true        (default — disables the entire auto-config when false)
 * # ultima-nexus.logging.level = DEBUG          (entry / exit record level; per-entity @Logged(level=...) wins)
 * # ultima-nexus.logging.arguments = false      (whether to render method arguments on entry records)
 * # ultima-nexus.logging.entry = true           (whether entry records are emitted at all)
 * # ultima-nexus.logging.exit = true            (whether exit records are emitted at all)
 * }
 *
 * @param  enabled   whether the framework logging is wired (when
 *                   {@code false}, the entire auto-config backs off
 *                   and no observation handler is registered;
 *                   defaults to {@code true}).
 * @param  level     the default level for entry / exit records when
 *                   the entity does not carry
 *                   {@code @Logged(level = ...)}; defaults to
 *                   {@link LogLevel#DEBUG}.
 * @param  arguments whether to render the method-argument list on
 *                   entry records when the entity does not carry
 *                   {@code @Logged(arguments = ...)}; defaults to
 *                   {@code false} for log-volume and PII reasons.
 * @param  entry     whether entry records are emitted when the entity
 *                   does not carry {@code @Logged(entry = ...)};
 *                   defaults to {@code true}.
 * @param  exit      whether exit records are emitted when the entity
 *                   does not carry {@code @Logged(exit = ...)};
 *                   defaults to {@code true}.
 * @author           Malcolm Rozé
 * @see              dev.daymor.ultimanexus.jvm.annotation.Logged
 * @since            0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.logging")
public record LoggingProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("DEBUG") LogLevel level,
    @DefaultValue("false") boolean arguments, @DefaultValue("true") boolean entry, @DefaultValue("true") boolean exit) {

    /** Programmatic factory for tests and explicit overrides. */
    public static LoggingProperties defaults() {

        return new LoggingProperties(true, LogLevel.DEBUG, false, true, true);
    }
}
