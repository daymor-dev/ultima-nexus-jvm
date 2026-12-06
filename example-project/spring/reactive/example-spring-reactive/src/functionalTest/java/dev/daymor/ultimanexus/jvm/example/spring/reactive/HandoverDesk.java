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

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

/**
 * The only way a {@link Handover} is created: it saves through the generated service, which the stack keeps with
 * {@code SAVE_INTERNAL} while exposing no create route.
 *
 * {@snippet :
 *
 * @Import(HandoverDesk.class)
 * class SomeFT {}
 * }
 *
 * @param  scopes   resolves the caller's ownership scope.
 * @param  registry the ownership policies.
 * @param  service  the generated handover service.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@RestController
record HandoverDesk(ReactiveScopeResolver scopes, OwnershipRegistry registry, HandoverService service) {

    /**
     * Hands a parcel over on behalf of the caller, who becomes the owner.
     *
     * @param  body the request body, carrying the label.
     * @return      the stored handover's identifier and status.
     */
    // Mapped without the API prefix: the framework's WebFlux configurer prepends it to application controllers.
    @PostMapping("/handover-desk")
    @ResponseStatus(HttpStatus.CREATED)
    Mono<Map<String, Object>> place(@RequestBody final Map<String, String> body) {

        return scopes.scopeFor(registry.policyFor("Handover").orElseThrow())
            .flatMap(scope -> ReactorFlow
                .toMono(service.save(scope, HandoverEntity.builder().label(body.get("label")).build())))
            .map(saved -> Map.of("id", String.valueOf(saved.getId()), "status", String.valueOf(saved.getStatus())));
    }
}
