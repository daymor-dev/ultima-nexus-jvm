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

package dev.daymor.ultimanexus.jvm.processor.java.spring.schedule;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;

/**
 * One business action paired with the {@code @Schedule} declaration that
 * drives it.
 *
 * <p>
 * The pairing is resolved once by {@link SchedulableActions} so the
 * registrar generator never has to match declarations against actions
 * itself.
 * </p>
 *
 * {@snippet :
 *
 * ScheduledAction scheduled = new ScheduledAction(action, directive);
 * }
 *
 * @param  action    the action the clock invokes.
 * @param  directive the declaration naming the cadence.
 * @author           Malcolm Rozé
 * @see              SchedulableActions
 * @since            0.9.0
 */
@Internal
public record ScheduledAction(ActionDescriptor action, ScheduleDirective directive) {

    /**
     * Canonical constructor performing null-validation.
     *
     * @param action    the scheduled action.
     * @param directive the schedule declaration.
     */
    public ScheduledAction {

        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(directive, "directive");
    }
}
