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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByBusinessKey;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByBusinessKeyOwned;

/**
 * Reactive input port reading one row of an owned entity by its business key, taking the caller's scope as an argument.
 *
 * <p>
 * A row outside the scope completes empty, which the transport reports as the same {@code 404} an absent key produces:
 * answering {@code 403} would confirm the key is real.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Coupon> coupon = port.findByBusinessKey(scope, "SPRING-10");
 * }
 *
 * @param  <K> The business key type.
 * @param  <M> The model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindByIdOwned
 * @since      0.9.0
 */
public interface ReactiveInputPortFindByBusinessKeyOwned<K, M> extends ReactiveInputPortFindByBusinessKey<K, M> {

    /**
     * The scope-taking output port the lookup delegates to.
     *
     * @return the port.
     */
    ReactiveOutputPortFindByBusinessKeyOwned<K, M> getReactiveOutputPortFindByBusinessKeyOwned();

    @Override
    default ReactiveOutputPortFindByBusinessKey<K, M> getReactiveOutputPortFindByBusinessKey() {

        return getReactiveOutputPortFindByBusinessKeyOwned();
    }

    @Override
    default Flow.Publisher<M> findByBusinessKey(final OwnershipScope scope, final K businessKey) {

        return getReactiveOutputPortFindByBusinessKeyOwned().findByBusinessKey(scope, businessKey);
    }
}
