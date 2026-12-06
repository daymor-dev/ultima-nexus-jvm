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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import reactor.core.publisher.Mono;

/**
 * Reactive Spring WebFlux controller interface exposing {@code GET /by-business-key/{value}} for an entity whose
 * business key is one property.
 *
 * <p>
 * The lookup runs within the caller's ownership scope and a row outside it answers {@code 404}, exactly as a missing
 * key
 * does. A compound key has one path segment per property and is routed by the generated controller itself through
 * {@link ReactiveControllerFindByBusinessKeyReply}.
 * </p>
 *
 * {@snippet :
 *
 * @RestController
 * @RequestMapping("/api/accounts")
 * public class AccountController implements ReactiveControllerFindByBusinessKey<String, Account, AccountResponse> {
 *
 * }
 *
 * // GET /api/accounts/by-business-key/ACC-1
 * }
 *
 * @param  <K>   The business key type.
 * @param  <M>   The model.
 * @param  <OUT> The response type.
 * @author       Malcolm Rozé
 * @see          ReactiveControllerFindById
 * @since        0.9.0
 */
public interface ReactiveControllerFindByBusinessKey<K, M, OUT>
    extends ReactiveControllerFindByBusinessKeyReply<K, M, OUT> {

    /**
     * Finds the row holding the key.
     *
     * @param  businessKey The business key, from the path.
     * @return             {@code 200 OK} with the body, or {@code 404 Not Found}.
     */
    @GetMapping("/by-business-key/{value}")
    default Mono<ResponseEntity<OUT>> findByBusinessKey(@PathVariable("value") final K businessKey) {

        return businessKeyReply(businessKey);
    }
}
