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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.Optional;
import java.util.Set;

import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Spring Security implementation of
 * {@link SecurityContextAccessor} that bridges
 * {@link SecurityContextHolder} to the framework's vendor-neutral
 * {@link Principal} record.
 *
 * <p>
 * Returns {@link Optional#empty()} when no
 * {@link org.springframework.security.core.Authentication} is bound to the current thread or when
 * the binding is the anonymous-authentication placeholder
 * (Spring Security's {@code AnonymousAuthenticationToken} — its
 * {@code isAuthenticated()} returns {@code true} but its
 * principal is the literal string {@code "anonymousUser"}).
 * </p>
 *
 * <p>
 * Roles are derived from
 * {@link org.springframework.security.core.Authentication#getAuthorities()} with the standard
 * {@code "ROLE_"} prefix stripped — applications work in terms of
 * {@code "USER"} / {@code "ADMIN"} regardless of Spring's
 * internal authority-naming convention. The claim map is empty in
 * this base implementation; subclasses backing the JWT resource
 * server populate claims from the bound {@code Jwt} principal.
 * </p>
 *
 * <p>
 * Registered as a {@code @Bean} by the
 * {@code configuration-spring-security} auto-configuration; an
 * application supplying its own {@link SecurityContextAccessor}
 * bean wins via the standard {@code @ConditionalOnMissingBean}
 * back-off rule.
 * </p>
 *
 * {@snippet :
 *
 * SecurityContextAccessor accessor = new SpringSecurityContextAccessor();
 *
 * accessor.currentPrincipal().ifPresent(p -> log.info("Acting as {} with roles {}", p.name(), p.roles()));
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityContextHolder
 * @since  0.9.0
 */
public class SpringSecurityContextAccessor implements SecurityContextAccessor {

    @Override
    public Optional<Principal> currentPrincipal() {

        return AuthenticationPrincipals.toPrincipal(SecurityContextHolder.getContext().getAuthentication());
    }

    @Override
    public boolean hasRole(final String role) {

        return currentPrincipal().map(principal -> principal.hasRole(role)).orElse(false);
    }

    @Override
    public Set<String> currentRoles() {

        return currentPrincipal().map(Principal::roles).orElseGet(Set::of);
    }
}
