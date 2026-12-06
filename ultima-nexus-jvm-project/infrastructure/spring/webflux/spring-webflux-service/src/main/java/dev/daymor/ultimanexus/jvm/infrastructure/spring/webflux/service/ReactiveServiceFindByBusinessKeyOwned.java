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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindByBusinessKeyOwned;

/**
 * Reactive service reading one row of an owned entity by its business key within the caller's scope.
 *
 * <p>
 * Called without a scope, the service reads as the acting system actor when there is one (a job or a consumer running
 * on
 * its own behalf) and among the rows of no owner otherwise, the way {@link ReactiveServiceFindByIdOwned} reads by id.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Coupon> coupon = service.findByBusinessKey(scope, "SPRING-10");
 * }
 *
 * @param  <K> The business key type.
 * @param  <M> The model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceFindByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServiceFindByBusinessKeyOwned<K, M>
    extends ReactiveServiceActingScope, ReactiveInputPortFindByBusinessKeyOwned<K, M> {

    @Override
    default Flow.Publisher<M> findByBusinessKey(final OwnershipScope scope, final K businessKey) {

        return getReactiveOutputPortFindByBusinessKeyOwned().findByBusinessKey(scope, businessKey);
    }

    @Override
    default Flow.Publisher<M> findByBusinessKey(final K businessKey) {

        return asActor(scope -> findByBusinessKey(scope, businessKey),
            () -> ReactiveInputPortFindByBusinessKeyOwned.super.findByBusinessKey(businessKey));
    }
}
