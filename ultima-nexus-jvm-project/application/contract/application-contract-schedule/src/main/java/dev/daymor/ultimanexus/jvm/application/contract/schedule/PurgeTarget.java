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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.util.List;

/**
 * What a purge run works on: a name and the rules, each one a bounded keyed delete, that it applies in order.
 *
 * <p>
 * An {@link ExpiryTarget} contributes the rule for expired rows and, when it declares them, the rule for spent
 * rows; a {@link ChildlessTarget} contributes the rule for parents that lost their last child. The purgers run each
 * rule with its own batch budget.
 * </p>
 *
 * {@snippet :
 *
 * List<PurgeStep> steps = target.steps();
 * }
 *
 * @author Malcolm Rozé
 * @see    PurgeStep
 * @since  0.9.0
 */
public interface PurgeTarget {

    /**
     * Returns the purge's schedule name.
     *
     * @return the name.
     */
    String name();

    /**
     * Returns the rules of the purge, in the order they run.
     *
     * @return at least one rule.
     */
    List<PurgeStep> steps();
}
