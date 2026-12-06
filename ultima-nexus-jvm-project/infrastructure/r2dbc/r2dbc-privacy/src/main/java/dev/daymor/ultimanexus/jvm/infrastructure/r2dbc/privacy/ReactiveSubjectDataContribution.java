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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * How one entity answers a privacy request, without blocking.
 *
 * <p>
 * The reactive peer of the blocking per-entity contribution. The annotation
 * processor emits one implementation per entity holding personal data on
 * the reactive stack, and the reactive orchestrator drives them in graph
 * order.
 * </p>
 *
 * <p>
 * It exists as a separate seam rather than a blocking contribution wrapped
 * at the boundary because wrapping would mean calling {@code block()} on
 * the event loop — the one thing a reactive application must never do, and
 * something the rest of this framework's reactive stack does nowhere.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class OrderReactiveSubjectDataContribution implements ReactiveSubjectDataContribution {
 *
 *     @Override
 *     public String entityType() {
 *
 *         return "Order";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSubjectErasureOrchestrator
 * @since  0.9.0
 */
public interface ReactiveSubjectDataContribution {

    /**
     * Returns the simple name of the entity this contribution answers for.
     *
     * @return the entity type.
     */
    String entityType();

    /**
     * Returns how far this entity sits from the data subject.
     *
     * <p>
     * An erasure clears the furthest entities first, so a row is always
     * cleared before the row it references. The subject itself is
     * {@code 0}.
     * </p>
     *
     * @return the hop count from the subject.
     */
    int erasureOrder();

    /**
     * Streams the subject's rows from this entity.
     *
     * @param  subject the data subject being answered for.
     * @return         the rows, empty when this entity holds none.
     */
    Flux<SubjectRecord> read(SubjectRef subject);

    /**
     * Clears the subject's personal data in this entity.
     *
     * @param  subject  the data subject being erased.
     * @param  strategy how to remove the data.
     * @return          how many rows were affected.
     */
    Mono<Long> erase(SubjectRef subject, ErasureStrategy strategy);
}
