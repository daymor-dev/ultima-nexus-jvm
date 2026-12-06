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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.CronSyntax;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Pairs each {@code @Schedule} declaration with the business action it
 * drives, rejecting declarations a clock could never fire.
 *
 * <p>
 * A scheduled run arrives with no request and therefore no entity to act
 * on, so only the target-free action shapes can be scheduled: a static
 * factory, a static query, or a bulk mutation over the whole set. An
 * instance-scoped action needs an entity id that only a caller can supply;
 * scheduling one is reported as a build error rather than accepted into a
 * registration that could never run.
 * </p>
 *
 * {@snippet :
 *
 * List<ScheduledAction> scheduled = SchedulableActions.resolve(actions, directives, sourceType, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleRegistrarGenerator
 * @since  0.9.0
 */
@Internal
public final class SchedulableActions {

    /** The opening of every schedule diagnostic. */
    private static final String PREFIX = "The @Schedule on \"";

    private SchedulableActions() {

        // Not instantiable
    }

    /**
     * Pairs each {@code @Schedule} declaration with its action from a
     * language-neutral declaration, reporting rejections through the
     * neutral diagnostic sink so both front ends validate identically.
     *
     * @param  actions     the resolved business actions.
     * @param  directives  the {@code @Schedule} declarations in source order.
     * @param  sourceType  the declaration the diagnostics are attached to.
     * @param  environment the diagnostic sink.
     * @return             the valid pairings in declaration order.
     */
    public static List<ScheduledAction> resolve(
        final List<ActionDescriptor> actions, final List<ScheduleDirective> directives, final SourceType sourceType,
        final SourceEnvironment environment) {

        return pair(actions, directives, (message) -> environment.error(message, sourceType));
    }

    private static List<ScheduledAction> pair(
        final List<ActionDescriptor> actions, final List<ScheduleDirective> directives,
        final Consumer<String> reportError) {

        final List<ScheduledAction> scheduled = new ArrayList<>();

        for (final ScheduleDirective directive: directives) {

            final ActionDescriptor action = findAction(actions, directive.methodName());

            if (action == null) {

                reportError.accept(notAnActionMessage(directive));
            } else if (isSchedulable(action)) {

                if (hasWellFormedCadence(directive, reportError)) {

                    scheduled.add(new ScheduledAction(action, directive));
                }
            } else {

                reportError.accept(needsTargetMessage(directive));
            }
        }
        return List.copyOf(scheduled);
    }

    private static boolean hasWellFormedCadence(final ScheduleDirective directive, final Consumer<String> reportError) {

        if (!directive.isCron()) {

            return true;
        }
        final String problem = CronSyntax.validate(directive.cron());

        if (problem == null) {

            return true;
        }
        reportError.accept(malformedCronMessage(directive, problem));
        return false;
    }

    /**
     * Returns whether a clock can invoke the action with no caller-supplied
     * target.
     *
     * @param  action the action to classify.
     * @return        {@code true} when the action needs no entity id.
     */
    public static boolean isSchedulable(final ActionDescriptor action) {

        return action.isStatic() || action.isBulk();
    }

    private static String notAnActionMessage(final ScheduleDirective directive) {

        return PREFIX
            + directive.methodName()
            + "\" does not name a business action. Add @Action to the method so the framework generates the use case"
            + " the schedule fires.";
    }

    private static String malformedCronMessage(final ScheduleDirective directive, final String problem) {

        return PREFIX
            + directive.methodName()
            + "\" has a malformed cron expression \""
            + directive.cron()
            + "\": "
            + problem
            + '.';
    }

    private static String needsTargetMessage(final ScheduleDirective directive) {

        return PREFIX
            + directive.methodName()
            + "\" cannot be scheduled: the method acts on a single entity, and a scheduled run supplies no entity to"
            + " act on. Schedule a static method or a bulk action (@Action(bulk = true)) instead, which run across the"
            + " set rather than one row.";
    }

    private static @Nullable
        ActionDescriptor findAction(final List<ActionDescriptor> actions, final String methodName) {

        for (final ActionDescriptor action: actions) {

            if (action.methodName().equals(methodName)) {

                return action;
            }
        }
        return null;
    }
}
