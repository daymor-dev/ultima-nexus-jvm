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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * How one entity answers a privacy request about a data subject.
 *
 * <p>
 * The annotation processor emits one implementation per entity holding
 * personal data, each knowing how to find that entity's rows for a subject,
 * which values to report, and how to clear them. The orchestrator collects
 * every contribution and drives them in graph order, so no runtime
 * reflection over the entity model is needed.
 * </p>
 *
 * <p>
 * Implementations are generated rather than hand-written. An application
 * that needs different behaviour for one entity supplies its own bean for
 * that entity's contribution, and it replaces the generated one.
 * </p>
 *
 * {@snippet :
 * @Component
 * public class OrderSubjectDataContribution implements SubjectDataContribution {
 *
 *     @Override
 *     public String entityType() {
 *
 *         return "Order";
 *     }
 *
 *     @Override
 *     public int erasureOrder() {
 *
 *         return 1;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectErasureOrchestrator
 * @since  0.9.0
 */
public interface SubjectDataContribution {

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
     * cleared before the row it references — otherwise a hard delete fails
     * on the constraint between them. The subject itself is {@code 0}.
     * </p>
     *
     * @return the hop count from the subject.
     */
    int erasureOrder();

    /**
     * Reads the subject's rows from this entity.
     *
     * @param  subject the data subject being answered for.
     * @return         the rows, empty when this entity holds none.
     */
    List<SubjectRecord> read(SubjectRef subject);

    /**
     * Clears the subject's personal data in this entity.
     *
     * @param  subject  the data subject being erased.
     * @param  strategy how to remove the data.
     * @return          how many rows were affected.
     */
    long erase(SubjectRef subject, ErasureStrategy strategy);
}
