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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Reports what the framework's {@code SecurityContextAccessor} sees while a
 * reactive request is being handled.
 *
 * <p>
 * Exists because the thing under test cannot be observed from outside: the
 * accessor answers from whatever context the <em>calling</em> thread carries, so
 * reading it from a test method proves nothing about a request. This endpoint
 * asks it from inside the request instead, on the thread that actually runs the
 * handler — the same position every real consumer of the accessor occupies: a
 * generated service's authorization check, a principal-stamped log record, or a
 * serializer deciding whether a field may be disclosed.
 * </p>
 *
 * <p>
 * The accessor is read inside {@code fromCallable} rather than in the method
 * body: a reactive handler returns its publisher before any work happens, so a
 * value read in the body would be read at assembly time, outside the request's
 * context. Deferring it to subscription is what puts the read where a real
 * consumer's read happens.
 * </p>
 *
 * {@snippet :
 *
 * @Import(PrincipalProbeController.class)
 * class SomeFT {}
 * }
 *
 * @param  accessor the accessor the application wired.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@RestController
record PrincipalProbeController(SecurityContextAccessor accessor) {

    /**
     * Reports whether a principal was resolved, and which roles it lifted.
     *
     * @return the probe result.
     */
    // Mapped without the API prefix: the framework's WebFlux configurer prepends it to every
    // application REST controller, so spelling it here would mount the probe under /api/api.
    @GetMapping("/principal-probe")
    Mono<Map<String, Object>> probe() {

        return Mono.fromCallable(() -> Map.of("present", accessor.currentPrincipal().isPresent(), "hasUser",
            accessor.hasRole("USER"), "hasAdmin", accessor.hasRole("ADMIN"), "hasAuditor", accessor.hasRole("AUDITOR"),
            "roles", accessor.currentRoles(), "name", accessor.currentPrincipal().map(Principal::name).orElse(""), "id",
            accessor.currentPrincipal().map(Principal::id).orElse("")));
    }
}
