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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.security.config.annotation.method.configuration.EnableReactiveMethodSecurity;

/**
 * Spring Boot auto-configuration that switches on Spring Security's
 * reactive method security for a WebFlux application, so the
 * {@code @PreAuthorize} annotations the framework generates on reactive
 * handlers are evaluated.
 *
 * <p>
 * The reactive peer of {@link MethodSecurityAutoConfig}. A reactive
 * handler returns a publisher, and a blocking interceptor would read the
 * thread-local security context a WebFlux request never populates;
 * {@code @EnableReactiveMethodSecurity} instead evaluates each
 * expression against the reactive security context when the returned
 * publisher is subscribed. It uses the {@code AuthorizationManager}-based
 * interceptors Spring Security recommends, and backs off exactly as the
 * blocking configuration does: when the application enables reactive
 * method security itself, or when
 * {@code ultima-nexus.security.method-security.enabled=false}.
 * </p>
 *
 * {@snippet :
 * // Taking over reactive method security:
 * @Configuration
 * @EnableReactiveMethodSecurity
 * class ReactiveMethodSecurityConfig {}
 * }
 *
 * @author Malcolm Rozé
 * @see    MethodSecurityAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(EnableReactiveMethodSecurity.class)
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnProperty(prefix = "ultima-nexus.security.method-security", name = "enabled", matchIfMissing = true)
@ConditionalOnMissingBean(name = "preAuthorizeAuthorizationMethodInterceptor")
@EnableReactiveMethodSecurity
public class ReactiveMethodSecurityAutoConfig {

    // Configuration is carried entirely by the annotations above.
}
