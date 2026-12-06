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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import dev.daymor.ultimanexus.jvm.configuration.spring.config.DeprecatedAlias;
import dev.daymor.ultimanexus.jvm.configuration.spring.config.DeprecatedAliases;

/**
 * Keeps the deprecated {@code ultima-nexus.security.enabled=false} working by mapping it onto the per-concern
 * switches that replaced it.
 *
 * <p>
 * {@code enabled=false} used to be all-or-nothing: it removed the framework's security beans and excluded Spring
 * Security's auto-configurations. It now means exactly "no HTTP enforcement": the filter chain mode becomes
 * {@code permit-all} and method security is switched off. No bean is removed and no Spring auto-configuration is
 * excluded, so ownership scoping, field restriction and the other data-layer security stay in place.
 * </p>
 *
 * <p>
 * The mapped values are registered as the lowest precedence source, so a key the application sets itself
 * ({@code filter-chain.mode} or {@code method-security.enabled}) wins over the alias. With the alias unset or
 * {@code true} nothing changes.
 * </p>
 *
 * {@snippet :
 * // ultima-nexus.security.enabled=false
 * // -> ultima-nexus.security.filter-chain.mode=permit-all
 * // -> ultima-nexus.security.method-security.enabled=false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SecurityEnabledAliasPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name under which the mapped values are registered. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusSecurityEnabledAlias";

    /** The deprecated switch. */
    public static final String ENABLED_PROPERTY = "ultima-nexus.security.enabled";

    /** The filter chain mode the alias maps to. */
    public static final String MODE_PROPERTY = "ultima-nexus.security.filter-chain.mode";

    /** The method security switch the alias maps to. */
    public static final String METHOD_SECURITY_PROPERTY = "ultima-nexus.security.method-security.enabled";

    /** The deprecated key and the key that replaces it, for the startup warning. */
    private static final List<DeprecatedAlias> ALIASES = List.of(new DeprecatedAlias(ENABLED_PROPERTY, MODE_PROPERTY));

    /** Where the deprecation warning goes; replayed once Spring Boot has configured logging. */
    // Deferred logs are handed in per instance; they cannot be static.
    @SuppressWarnings("PMD.ProperLogger")
    private final Log log;

    /**
     * Creates the post-processor.
     *
     * @param logFactory injected by Spring Boot; defers the log until logging is configured.
     */
    public SecurityEnabledAliasPostProcessor(final DeferredLogFactory logFactory) {

        log = logFactory.getLog(SecurityEnabledAliasPostProcessor.class);
    }

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        DeprecatedAliases.warn(environment, log, ALIASES);

        final boolean disabled = Binder.get(environment)
            .bind(ENABLED_PROPERTY, Boolean.class)
            .map(enabled -> !enabled)
            .orElse(Boolean.FALSE);

        if (!disabled) {

            return;
        }

        final Map<String, Object> mapped = new LinkedHashMap<>(2);
        mapped.put(MODE_PROPERTY, "permit-all");
        mapped.put(METHOD_SECURITY_PROPERTY, "false");
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, mapped));
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}
