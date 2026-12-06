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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.web.cors.CorsConfiguration;

/**
 * Spring Boot auto-configuration that registers the framework's
 * application-wide {@link org.springframework.web.cors.CorsConfigurationSource}.
 *
 * <p>
 * This class holds only what both stacks genuinely share: the bound
 * {@link CorsProperties} and the {@link CorsConfiguration} built from
 * them. Everything typed against a stack lives in that stack's own
 * configuration — the source and {@code CorsFilter} registration in
 * {@link ServletCorsConfig}, the {@code CorsWebFilter} in
 * {@link ReactiveCorsConfig} — each gated on the application type, so
 * exactly one is ever active. A reactive application used to bind the
 * properties, publish a source bean, and emit no CORS header at all,
 * because a servlet filter registration is inert on WebFlux.
 * </p>
 *
 * <p>
 * That split is load-bearing rather than tidiness. Spring reflects over
 * every method of a configuration class to evaluate a condition on any
 * one of them, and {@code CorsConfigurationSource} — the servlet
 * interface — declares a method taking {@code HttpServletRequest}, so on
 * a reactive-only classpath the type cannot be loaded at all. Either a
 * servlet-typed bean method or a servlet-typed bean definition on the
 * shared class therefore failed the whole application with
 * {@code Failed to introspect Class …} before any condition could
 * exclude it, during AOT processing as well as at runtime. It is the substrate the per-entity
 * {@code @Secured(cors = @Cors(...))} overlay layers on top of: the
 * global filter covers every endpoint uniformly, and a per-entity
 * {@code @CrossOrigin} locks an individual controller to a tighter
 * matrix at the handler level. The {@link org.springframework.web.cors.CorsConfigurationSource}
 * bean is also exposed for components that want the resolved policy by
 * type.
 * </p>
 *
 * <p>
 * Per-environment policies use Spring's standard profile-specific
 * property sources rather than profile-keyed bean variants: shared
 * defaults live in {@code application.properties} and an environment
 * narrows the origin allow-list in {@code application-prod.properties}
 * via relaxed binding. There is one bean; the bound values differ by
 * active profile.
 * </p>
 *
 * <p>
 * Activation is conditional: the auto-configuration runs only when
 * Spring's web CORS support ({@link CorsConfiguration}) is on the
 * classpath, no application-supplied {@code CorsConfigurationSource}
 * is already registered, and {@code ultima-nexus.cors.enabled} is set
 * to {@code true}. Leaving the toggle off keeps the framework from
 * silently opening a cross-origin policy on an application that has
 * not asked for one.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.cors.enabled          = true
 * ultima-nexus.cors.allowed-origins  = https://app.example.com
 * ultima-nexus.cors.allow-credentials = true
 * }
 *
 * @author Malcolm Rozé
 * @see    CorsProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(CorsProperties.class)
@ConditionalOnClass(CorsConfiguration.class)
@ConditionalOnProperty(prefix = "ultima-nexus.cors", name = "enabled", havingValue = "true")
@Import({
    TenantCorsConfig.class, ServletCorsConfig.class, ReactiveCorsConfig.class
})
public class CorsAutoConfig {

    // Shared policy lives in CorsPolicy; each stack's own configuration builds its source from it.
}
