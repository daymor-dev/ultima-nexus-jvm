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

package dev.daymor.ultimanexus.jvm.application.port.output.readable;

import java.util.Optional;

/**
 * Output port for retrieving an entity by its business key (natural id).
 *
 * <p>
 * {@code OutputPortFindByBusinessKey} is the outbound contract the
 * application layer uses to look up the single entity whose
 * {@code @BusinessKey} field equals a given value — the inverse-of-id
 * sibling of {@link OutputPortFindById}. A business key is unique, so the
 * result is a single {@link Optional}, never a page. Infrastructure
 * adapters (the generated Spring Data repository) implement this by
 * loading through Hibernate's natural-id access so the lookup benefits
 * from the natural-id cache.
 * </p>
 *
 * {@snippet :
 *
 * Optional<Payment> payment = outputPort.findByBusinessKey("INV-12345");
 * }
 *
 * @param  <K> The business-key value type (the natural-id field type).
 * @param  <M> The model type.
 * @author     Malcolm Rozé
 * @see        OutputPortFindById
 * @since      0.9.0
 */
public interface OutputPortFindByBusinessKey<K, M> {

    /**
     * Retrieves the entity whose business key equals {@code businessKey}.
     *
     * @param  businessKey The business-key value to look up.
     * @return             An {@link Optional} containing the entity when
     *                     one matches, or empty.
     */
    Optional<M> findByBusinessKey(K businessKey);
}
