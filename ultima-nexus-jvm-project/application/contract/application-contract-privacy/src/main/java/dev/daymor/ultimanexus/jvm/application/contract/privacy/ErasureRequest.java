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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

/**
 * The body of a request to erase a data subject.
 *
 * <p>
 * Carries the strategy alone. The strategy is chosen per request rather
 * than declared on the entity because the same application legitimately
 * erases different subjects differently — a customer with invoices under
 * retention is anonymized, a lead who never transacted is deleted outright.
 * </p>
 *
 * <p>
 * It lives in the neutral contract rather than beside one controller
 * because every transport that accepts an erasure sends this same body, and
 * the typed client has to name the type it posts.
 * </p>
 *
 * {@snippet :
 *
 * ErasureRequest request = new ErasureRequest(ErasureStrategy.HARD_DELETE);
 *
 * ErasureStrategy strategy = request.resolvedStrategy();
 * }
 *
 * @param  strategy how to remove the subject's data, or {@code null} to
 *                  anonymize.
 * @author          Malcolm Rozé
 * @see             ErasureReport
 * @since           0.9.0
 */
public record ErasureRequest(@Nullable ErasureStrategy strategy) {

    /**
     * Returns the strategy to apply, defaulting to anonymization.
     *
     * <p>
     * Anonymizing is the default because it is the strategy that stays
     * lawful in the most situations: it removes the person without removing
     * rows that other records still reference.
     * </p>
     *
     * @return the resolved strategy.
     */
    public ErasureStrategy resolvedStrategy() {

        if (strategy == null) {

            return ErasureStrategy.ANONYMIZE;
        }
        return strategy;
    }
}
