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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * A hand-written route beside the generated {@code Consignment} controller: recalling a consignment is an
 * administrator's decision.
 *
 * <p>
 * The role is not checked here. {@link ConsignmentRecallRoles} declares it, and the framework's reactive filter chain
 * refuses the exchange before this controller runs: {@code 401} without a token, {@code 403} without the role. The
 * handler holds only what recalling means.
 * </p>
 *
 * {@snippet :
 *
 * POST /api/consignments/{id}/recall  // ADMIN only
 * GET  /api/consignments/{id}/recall  // any signed-in caller
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
public class ConsignmentRecalls {

    /** The member naming the consignment. */
    private static final String CONSIGNMENT = "consignment";

    /** The member telling whether it was recalled. */
    private static final String RECALLED = "recalled";

    /** The consignments recalled so far; kept in memory because the example is about who may recall. */
    private final Set<UUID> recalled = ConcurrentHashMap.newKeySet();

    /**
     * Recalls a consignment.
     *
     * <p>
     * Mapped without the API prefix, which the framework prepends to every application REST controller.
     * </p>
     *
     * @param  id the consignment.
     * @return    what was recalled.
     */
    @PostMapping("/consignments/{id}/recall")
    public Mono<Map<String, Object>> recall(@PathVariable final UUID id) {

        return Mono.fromCallable(() -> {

            recalled.add(id);

            return Map.of(CONSIGNMENT, id, RECALLED, true);
        });
    }

    /**
     * Reports whether a consignment was recalled; open to any signed-in caller.
     *
     * @param  id the consignment.
     * @return    whether it was recalled.
     */
    @GetMapping("/consignments/{id}/recall")
    public Mono<Map<String, Object>> status(@PathVariable final UUID id) {

        return Mono.fromCallable(() -> Map.of(CONSIGNMENT, id, RECALLED, isRecalled(id)));
    }

    /**
     * Whether a consignment was recalled.
     *
     * @param  id the consignment.
     * @return    {@code true} once recalled.
     */
    public boolean isRecalled(final UUID id) {

        return recalled.contains(id);
    }
}
