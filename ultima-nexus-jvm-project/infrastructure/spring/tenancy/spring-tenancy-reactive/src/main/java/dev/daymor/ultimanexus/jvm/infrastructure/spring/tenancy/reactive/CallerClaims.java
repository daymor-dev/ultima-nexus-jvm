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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.util.Map;

import reactor.core.publisher.Mono;

/**
 * The validated claims of the caller a reactive request was authenticated as.
 *
 * <p>
 * Read inside the request's reactive chain, after authentication, from the security context the chain carries;
 * it completes empty when nobody is authenticated. Kept as a seam so the tenancy runtime does not depend on the
 * security implementation that authenticates the caller.
 * </p>
 *
 * {@snippet :
 *
 * CallerClaims claims = () -> ReactiveSecurityContextHolder.getContext()
 *     .flatMap(context -> Mono.justOrEmpty(AuthenticationPrincipals.toPrincipal(context.getAuthentication())))
 *     .map(Principal::claims);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveClaimTenantFilter
 * @since  0.9.0
 */
@FunctionalInterface
public interface CallerClaims {

    /**
     * The authenticated caller's claims.
     *
     * @return the claims, or an empty {@link Mono} when nobody is authenticated.
     */
    Mono<Map<String, Object>> current();
}
