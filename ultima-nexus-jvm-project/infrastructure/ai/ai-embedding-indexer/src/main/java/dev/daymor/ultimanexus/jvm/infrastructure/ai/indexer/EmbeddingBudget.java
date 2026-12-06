/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import reactor.core.publisher.Mono;

/**
 * What the embedding quota leaves a sweep.
 *
 * {@snippet :
 *
 * EmbeddingBudget budget = () -> Mono.just(IndexAllowance.unlimited());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface EmbeddingBudget {

    /**
     * Reads the allowance now, without spending anything.
     *
     * {@snippet :
     *
     * IndexAllowance allowance = budget.allowance().block();
     * }
     *
     * @return a publisher of the allowance.
     */
    Mono<IndexAllowance> allowance();
}
