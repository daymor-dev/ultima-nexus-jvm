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

import java.util.function.Function;

import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindByBusinessKey;

/**
 * The reply of a reactive lookup by business key, without a route: {@code 200 OK} with the mapped body, or
 * {@code 404 Not Found} when no row of the caller's scope holds the key.
 *
 * <p>
 * A compound key has one path segment per key property, so its controller declares the route itself and answers through
 * this interface; a single-property key uses {@link ReactiveControllerFindByBusinessKey}, which adds the route.
 * </p>
 *
 * {@snippet :
 *
 * @GetMapping("/by-business-key/{region}/{code}")
 * public
 *     Mono<ResponseEntity<AccountResponse>> findByBusinessKey(@PathVariable String region, @PathVariable String code) {
 *
 *     return businessKeyReply(Map.of("region", region, "code", code));
 * }
 * }
 *
 * @param  <K>   The business key type.
 * @param  <M>   The model.
 * @param  <OUT> The response type.
 * @author       Malcolm Rozé
 * @see          ReactiveControllerFindById
 * @since        0.9.0
 */
public interface ReactiveControllerFindByBusinessKeyReply<K, M, OUT> extends ReactiveRequestScope {

    /**
     * The input port the lookup delegates to.
     *
     * @return the port.
     */
    ReactiveInputPortFindByBusinessKey<K, M> getReactiveInputPortFindByBusinessKey();

    /**
     * Maps the found model to the response body.
     *
     * @return the mapper.
     */
    Function<M, OUT> findByBusinessKeyResponseMapper();

    /**
     * Answers the lookup of the key within the caller's scope.
     *
     * @param  businessKey The business key.
     * @return             {@code 200 OK} with the body, or {@code 404 Not Found}.
     */
    default Mono<ResponseEntity<OUT>> businessKeyReply(final K businessKey) {

        return scoped(scope -> getReactiveInputPortFindByBusinessKey().findByBusinessKey(scope, businessKey)).next()
            .map(model -> readCachePolicy().ok(findByBusinessKeyResponseMapper().apply(model), null, null))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
