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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;

/**
 * Spring-managed service interface for finding an entity by its business
 * key, extending {@link InputPortFindByBusinessKey} with a read-only
 * transaction boundary.
 *
 * <p>
 * The interface applies {@code @Transactional(readOnly = true)} at the
 * type level so the natural-id lookup runs inside a read transaction,
 * mirroring {@link ServiceFindById}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class PaymentService implements ServiceFindByBusinessKey<String, Payment> {
 *
 *     // getOutputPortFindByBusinessKey() + getModelClass() supplied by the generated service
 * }
 * }
 *
 * @param  <K> The business-key value type.
 * @param  <M> The model type.
 * @author     Malcolm Rozé
 * @see        InputPortFindByBusinessKey
 * @see        ServiceFindById
 * @since      0.9.0
 */
public interface ServiceFindByBusinessKey<K, M> extends InputPortFindByBusinessKey<K, M> {

    /**
     * Finds a model by its business key inside a read-only transaction.
     *
     * <p>
     * The override is required so the {@code @Transactional} boundary is
     * applied: Spring's transaction proxy only intercepts a method the
     * service type declares — a {@code @Transactional} annotation on the
     * type does not weave the {@code default} method inherited from
     * {@link InputPortFindByBusinessKey}. Re-declaring it here (delegating
     * to the inherited default) gives the proxy a join point so the
     * natural-id lookup runs in the same transaction that committed the
     * write, reading a consistent snapshot.
     * </p>
     *
     * @param  businessKey The business-key value to look up.
     * @return             The matching entity.
     */
    @Override
    @Transactional(readOnly = true)
    default M findByBusinessKey(final K businessKey) {

        return InputPortFindByBusinessKey.super.findByBusinessKey(businessKey);
    }
}
