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

import java.util.List;
import java.util.Objects;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;

/**
 * Binds an inbound transport's configured principal into Spring Security's
 * thread-bound {@link SecurityContextHolder} for the duration of one command.
 *
 * <p>
 * A command-line invocation or a broker message has no signed-in user, so the
 * holder is empty and everything that asks who is acting — the ownership scope
 * above all — sees nobody. This binder installs an authenticated token for the
 * configured principal, its roles as {@code ROLE_} authorities so the
 * {@link SpringSecurityContextAccessor} reads them back unchanged, and on close
 * puts back whatever context the thread held before, so a pooled consumer thread
 * never carries one command's principal into the next.
 * </p>
 *
 * {@snippet :
 *
 * InboundPrincipalBinder binder = new SpringInboundPrincipalBinder();
 *
 * try (InboundTenantBinder.Scope ignored = binder.bind(new CliPrincipal("operator", Set.of("PAYROLL")))) {
 *
 *     service.save(model);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundPrincipalBinder
 * @see    SpringSecurityContextAccessor
 * @since  0.9.0
 */
public class SpringInboundPrincipalBinder implements InboundPrincipalBinder {

    /** The authority prefix Spring Security gives a role. */
    private static final String ROLE_PREFIX = "ROLE_";

    @Override
    public InboundTenantBinder.Scope bind(final InboundPrincipal principal) {

        Objects.requireNonNull(principal, "principal");
        final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();
        final SecurityContext previous = holder.getContext();
        final List<GrantedAuthority> authorities = principal.roles()
            .stream()
            .sorted()
            .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role))
            .toList();
        final SecurityContext acting = holder.createEmptyContext();
        acting
            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal.name(), null, authorities));
        holder.setContext(acting);
        return () -> holder.setContext(previous);
    }
}
