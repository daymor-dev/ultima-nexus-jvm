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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindByBusinessKey;

/**
 * Reactive service reading one row by its business key, signalling {@code NotFoundException} for a key no row holds,
 * the way {@link ReactiveServiceFindById} does for an identifier.
 *
 * {@snippet :
 *
 * Flow.Publisher<Account> account = service.findByBusinessKey("ACC-1");
 * // errors with NotFoundException when no row holds the key
 * }
 *
 * @param  <K> The business key type.
 * @param  <M> The model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceFindByBusinessKeyOwned
 * @since      0.9.0
 */
public interface ReactiveServiceFindByBusinessKey<K, M> extends ReactiveInputPortFindByBusinessKey<K, M> {

    /**
     * The model class, which names the entity in the error.
     *
     * @return the model class.
     */
    Class<M> getModelClass();

    @Override
    default Flow.Publisher<M> findByBusinessKey(final K businessKey) {

        return ReactiveNotFoundGuard.orNotFound(ReactiveInputPortFindByBusinessKey.super.findByBusinessKey(businessKey),
            getModelClass(), businessKey);
    }
}
