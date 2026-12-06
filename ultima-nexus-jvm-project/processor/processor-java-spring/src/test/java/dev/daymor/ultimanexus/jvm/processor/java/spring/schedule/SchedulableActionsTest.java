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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SchedulableActions}, verifying that only the
 * target-free action shapes are accepted and that every rejection is
 * reported as a build error.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SchedulableActionsTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Subject";

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.order";

    /** The scheduled method name used across the fixtures. */
    private static final String EXPIRE = "expireStale";

    /** A cron expression firing nightly at 02:00. */
    private static final String NIGHTLY_CRON = "0 0 2 * * *";

    /** A cron expression with a field missing. */
    private static final String MALFORMED_CRON = "0 0 2 * *";

    /** The cadence value meaning "unset". */
    private static final long UNSET = -1;

    /** The rejection every unschedulable shape reports. */
    private static final String NOT_SCHEDULABLE = "cannot be scheduled";

    private static ActionDescriptor action(final ActionShape shape) {

        return ActionDescriptor.of(EXPIRE, shape, List.of(), returnTypeFor(shape),
            new ActionEndpoint(EXPIRE, "POST", "", List.of(), false, "", "AUTO"));
    }

    private static TypeName returnTypeFor(final ActionShape shape) {

        if (shape == ActionShape.VOID) {

            return TypeName.VOID;
        }
        return ClassName.get(PACKAGE, "Order");
    }

    private static ScheduleDirective directive() {

        return new ScheduleDirective(EXPIRE, EXPIRE, NIGHTLY_CRON, UNSET, UNSET, 0, "");
    }

    private static
        List<ScheduledAction> resolve(final List<ActionDescriptor> actions, final FakeSourceEnvironment environment) {

        return SchedulableActions.resolve(actions, List.of(directive()),
            FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static String capturedError(final FakeSourceEnvironment environment) {

        assertThat(environment.recorded().errors()).hasSize(1);
        return environment.recorded().errors().getFirst();
    }

    @Test
    void shouldRejectMalformedCronExpressionAtBuildTime() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ScheduleDirective malformed = new ScheduleDirective(EXPIRE, EXPIRE, MALFORMED_CRON, UNSET, UNSET, 0, "");

        final List<ScheduledAction> scheduled = SchedulableActions.resolve(List.of(action(ActionShape.BULK_MUTATION)),
            List.of(malformed), FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of()), environment);

        assertThat(scheduled).isEmpty();
        assertThat(capturedError(environment)).contains("malformed cron expression").contains(MALFORMED_CRON);
    }

    @Test
    void shouldNotCheckTheCronOfRateDeclaration() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ScheduleDirective fixedRate = new ScheduleDirective(EXPIRE, EXPIRE, "", 5_000, UNSET, 0, "");

        final List<ScheduledAction> scheduled = SchedulableActions.resolve(List.of(action(ActionShape.BULK_MUTATION)),
            List.of(fixedRate), FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(), List.of()), environment);

        assertThat(scheduled).hasSize(1);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptStaticFactory() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(action(ActionShape.STATIC_FACTORY)), environment);

        assertThat(scheduled).hasSize(1);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptStaticQuery() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(action(ActionShape.STATIC_QUERY)), environment);

        assertThat(scheduled).hasSize(1);
    }

    @Test
    void shouldAcceptBulkMutation() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(action(ActionShape.BULK_MUTATION)), environment);

        assertThat(scheduled).hasSize(1);
    }

    @Test
    void shouldRejectSelfMutationNeedingTarget() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(action(ActionShape.SELF_MUTATION)), environment);

        assertThat(scheduled).isEmpty();
        assertThat(capturedError(environment)).as("explains the problem and the fix in the user's own terms")
            .contains(NOT_SCHEDULABLE)
            .contains("supplies no entity")
            .contains("bulk = true");
    }

    @Test
    void shouldRejectVoidActionNeedingTarget() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(action(ActionShape.VOID)), environment);

        assertThat(scheduled).isEmpty();
        assertThat(capturedError(environment)).contains(NOT_SCHEDULABLE);
    }

    @Test
    void shouldRejectQueryActionNeedingTarget() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(action(ActionShape.QUERY)), environment);

        assertThat(scheduled).isEmpty();
    }

    @Test
    void shouldRejectScheduleNamingNoAction() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<ScheduledAction> scheduled = resolve(List.of(), environment);

        assertThat(scheduled).isEmpty();
        assertThat(capturedError(environment)).as("points at the missing annotation")
            .contains("does not name a business action")
            .contains("@Action");
    }

    @Test
    void shouldClassifyOnlyTargetFreeShapesAsSchedulable() {

        assertThat(SchedulableActions.isSchedulable(action(ActionShape.STATIC_FACTORY))).isTrue();
        assertThat(SchedulableActions.isSchedulable(action(ActionShape.STATIC_QUERY))).isTrue();
        assertThat(SchedulableActions.isSchedulable(action(ActionShape.BULK_MUTATION))).isTrue();
        assertThat(SchedulableActions.isSchedulable(action(ActionShape.SELF_MUTATION))).isFalse();
        assertThat(SchedulableActions.isSchedulable(action(ActionShape.VOID))).isFalse();
        assertThat(SchedulableActions.isSchedulable(action(ActionShape.QUERY))).isFalse();
    }
}
