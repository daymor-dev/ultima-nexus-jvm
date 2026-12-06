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
import org.springframework.context.annotation.Conditional;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Spring Boot auto-configuration that switches on Spring Security's
 * method security for a blocking application, so the
 * {@code @PreAuthorize} annotations the framework generates are
 * evaluated.
 *
 * <p>
 * The processor emits {@code @PreAuthorize} for every {@code @PreAuth}
 * expression and every {@code @Action(roles = ...)} allow-list. Spring
 * Boot does not enable method security on its own, and an annotation
 * nothing evaluates is worse than none: the endpoint looks guarded and
 * answers every caller. Registering the infrastructure here means a
 * declared expression is enforced by default rather than only in an
 * application that remembered {@code @EnableMethodSecurity}.
 * </p>
 *
 * <p>
 * The cost is one advisor, applied only to beans whose methods carry a
 * method-security annotation, so it is registered unconditionally rather
 * than inferred from whether any entity declares an expression. It backs
 * off when the application enables method security itself — its own
 * {@code @EnableMethodSecurity} registers the same pre-authorize
 * interceptor first, with whatever attributes it chose — and when
 * {@code ultima-nexus.security.method-security.enabled=false}. Method
 * security is independent of the filter chain mode: with
 * {@code filter-chain.mode=permit-all} an anonymous call to a guarded method
 * is still refused unless this is switched off too. The reactive peer is
 * {@link ReactiveMethodSecurityAutoConfig}.
 * </p>
 *
 * {@snippet :
 * // Taking over method security, for example to add @Secured support:
 * @Configuration
 * @EnableMethodSecurity(securedEnabled = true)
 * class MethodSecurityConfig {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveMethodSecurityAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(EnableMethodSecurity.class)
@ConditionalOnProperty(prefix = "ultima-nexus.security.method-security", name = "enabled", matchIfMissing = true)
@Conditional(NotReactiveWebApplication.class)
@ConditionalOnMissingBean(name = "preAuthorizeAuthorizationMethodInterceptor")
@EnableMethodSecurity
public class MethodSecurityAutoConfig {

    // Configuration is carried entirely by the annotations above.
}
