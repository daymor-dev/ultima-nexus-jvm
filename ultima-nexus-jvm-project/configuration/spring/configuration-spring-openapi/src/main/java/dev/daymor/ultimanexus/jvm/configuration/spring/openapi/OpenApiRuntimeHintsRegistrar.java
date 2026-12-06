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

package dev.daymor.ultimanexus.jvm.configuration.spring.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * GraalVM {@link RuntimeHintsRegistrar} that registers the
 * reflection metadata the framework's OpenAPI surface needs at
 * native-image runtime.
 *
 * <p>
 * Two categories of types are covered:
 * </p>
 * <ol>
 * <li>The Swagger Core model classes the framework constructs
 * reflectively when building the default {@link OpenAPI} bean
 * ({@link Info}, {@link Contact}, {@link License},
 * {@link Server}). Springdoc's own auto-configurations register
 * hints for the types it constructs; the framework registers
 * hints for the types it constructs itself.</li>
 * <li>The framework's runtime-retained {@code DeprecatedApi}
 * annotation of whichever stack is on the classpath, which the
 * servlet {@code DeprecationHeaderInterceptor} or the reactive
 * {@code DeprecationHeaderWebFilter} reads at request time via
 * {@code Class#getAnnotation(...)}. Native image requires the
 * annotation type to be declared reachable for that call to
 * succeed. The types are registered by name, so this module
 * depends on neither stack's deprecation module and a reactive
 * application never gets the servlet API through it.</li>
 * </ol>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories} so Spring
 * Boot's AOT processing invokes it during native-image build.
 * </p>
 *
 * <p>
 * Generated controllers and DTO records are picked up by Spring
 * AOT's own {@code SpringFactoriesLoader}-driven reflection
 * registration (they live on the application classpath and are
 * already targets of Spring's component scanning), so this
 * registrar does NOT need to enumerate them.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    OpenApiAutoConfig
 * @since  0.9.0
 */
public final class OpenApiRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    /** The runtime marker of the servlet stack; named, not referenced, so a reactive classpath need not carry it. */
    static final String SERVLET_DEPRECATED_API
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecatedApi";

    /** The runtime marker of the reactive stack; named for the same reason. */
    static final String REACTIVE_DEPRECATED_API
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation.DeprecatedApi";

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.reflection()
            .registerType(OpenAPI.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(Info.class, MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(Contact.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(License.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(Server.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerTypeIfPresent(classLoader, SERVLET_DEPRECATED_API, MemberCategory.INVOKE_DECLARED_METHODS)
            .registerTypeIfPresent(classLoader, REACTIVE_DEPRECATED_API, MemberCategory.INVOKE_DECLARED_METHODS);
    }
}
