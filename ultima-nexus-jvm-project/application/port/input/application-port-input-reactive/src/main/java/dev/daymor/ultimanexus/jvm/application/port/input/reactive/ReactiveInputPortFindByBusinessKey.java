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

/**
 * Reactive input port reading one row by its business key.
 *
 * <p>
 * The scope-taking overload exists so a transport can call every read the same way: an entity that declares no
 * ownership ignores the scope, an owned one narrows by it (see {@link ReactiveInputPortFindByBusinessKeyOwned}).
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Account> account = port.findByBusinessKey("ACC-1");
 * }
 *
 * @param  <K> The business key type.
 * @param  <M> The model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindById
 * @since      0.9.0
 */
public interface ReactiveInputPortFindByBusinessKey<K, M> {

    /**
     * The output port the lookup delegates to.
     *
     * @return the port.
     */
    ReactiveOutputPortFindByBusinessKey<K, M> getReactiveOutputPortFindByBusinessKey();

    /**
     * Retrieves the row holding the business key.
     *
     * @param  businessKey The business key.
     * @return             A publisher emitting the found model, or completing empty.
     */
    default Flow.Publisher<M> findByBusinessKey(final K businessKey) {

        return getReactiveOutputPortFindByBusinessKey().findByBusinessKey(businessKey);
    }

    /**
     * Retrieves the row holding the business key; an entity without ownership ignores the scope.
     *
     * @param  scope       The caller's resolved scope.
     * @param  businessKey The business key.
     * @return             A publisher emitting the found model, or completing empty.
     */
    default Flow.Publisher<M> findByBusinessKey(final OwnershipScope scope, final K businessKey) {

        return findByBusinessKey(businessKey);
    }
}
