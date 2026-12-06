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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceMethod;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the workflow readers consuming a language-neutral
 * declaration.
 *
 * <p>
 * Covers the schedule, webhook and batch declarations, whose readers walk
 * methods and repeated annotations rather than a single attribute set.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralWorkflowReaderTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The single state component the fake type declares. */
    private static final String CODE = "code";

    /** The schedule annotation's fully qualified name. */
    private static final String SCHEDULE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Schedule";

    /** The webhook annotation's fully qualified name. */
    private static final String WEBHOOK_FQN = "dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable";

    /** The events annotation's fully qualified name. */
    private static final String EVENTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Events";

    /** The batch-import annotation's fully qualified name. */
    private static final String BATCH_IMPORT_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchImport";

    /** The batch-drain annotation's fully qualified name. */
    private static final String BATCH_DRAIN_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchDrain";

    /** A representative cron expression. */
    private static final String CRON = "0 0 * * * *";

    /** A representative scheduled method name. */
    private static final String SWEEP = "sweepExpired";

    /** A representative chunk size. */
    private static final int CHUNK_SIZE = 250;

    /** The return type of the scheduled fixture method. */
    private static final String VOID_RETURN = "void";

    /** A representative logical schedule name. */
    private static final String SCHEDULE_NAME = "expiry-sweep";

    /** A representative fixed rate, in milliseconds. */
    private static final long FIXED_RATE = 60_000L;

    /** A representative initial delay, in milliseconds. */
    private static final long INITIAL_DELAY = 5_000L;

    /** A representative offered event type. */
    private static final String CREATED_EVENT = "created";

    /** A second representative offered event type. */
    private static final String UPDATED_EVENT = "updated";

    /** A representative webhook registry path. */
    private static final String WEBHOOK_PATH = "/hooks/vouchers";

    /** A representative drain destination. */
    private static final String ARCHIVE = "archive";

    private static FakeSourceType typeCarrying(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    @Test
    void shouldReadNoScheduleWhenNoMethodAnnotated() {

        final List<ScheduleDirective> directives = ScheduleDirectiveReader.read(typeCarrying());

        assertThat(directives).isEmpty();
    }

    @Test
    void shouldFallBackToMethodNameWhenScheduleNameUnset() {

        final FakeSourceMethod method = FakeSourceMethod.of(SWEEP, VOID_RETURN)
            .withAnnotation(FakeSourceAnnotation.of(SCHEDULE_FQN).with("cron", CRON));
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final List<ScheduleDirective> directives = ScheduleDirectiveReader.read(type);

        assertThat(directives).hasSize(1);
        assertThat(directives.getFirst().methodName()).isEqualTo(SWEEP);
        assertThat(directives.getFirst().name()).isEqualTo(SWEEP);
        assertThat(directives.getFirst().cron()).isEqualTo(CRON);
        assertThat(directives.getFirst().fixedRate()).isEqualTo(-1);
        assertThat(directives.getFirst().initialDelay()).isZero();
    }

    @Test
    void shouldReadScheduleCadenceWhenWritten() {

        final FakeSourceAnnotation schedule = FakeSourceAnnotation.of(SCHEDULE_FQN)
            .with("name", SCHEDULE_NAME)
            .with("fixedRate", FIXED_RATE)
            .with("initialDelay", INITIAL_DELAY)
            .with("zone", "UTC");
        final FakeSourceMethod method = FakeSourceMethod.of(SWEEP, VOID_RETURN).withAnnotation(schedule);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final List<ScheduleDirective> directives = ScheduleDirectiveReader.read(type);

        assertThat(directives).hasSize(1);
        assertThat(directives.getFirst().name()).isEqualTo(SCHEDULE_NAME);
        assertThat(directives.getFirst().fixedRate()).isEqualTo(FIXED_RATE);
        assertThat(directives.getFirst().initialDelay()).isEqualTo(INITIAL_DELAY);
        assertThat(directives.getFirst().zone()).isEqualTo("UTC");
    }

    @Test
    void shouldResolveWebhookDisabledWhenAnnotationAbsent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final WebhookSubscribableConfig config = WebhookSubscribableConfigReader.resolve(typeCarrying(), environment);

        assertThat(config.enabled()).isFalse();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReportErrorWhenWebhookDeclaredWithoutEvents() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation webhook = FakeSourceAnnotation.of(WEBHOOK_FQN);

        final WebhookSubscribableConfig config
            = WebhookSubscribableConfigReader.resolve(typeCarrying(webhook), environment);

        assertThat(config.enabled()).isTrue();
        assertThat(environment.recorded().errors()).hasSize(1);
        assertThat(environment.recorded().errors().getFirst()).contains("@Events");
    }

    @Test
    void shouldReadWebhookEventTypesWhenEventsPresent() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation webhook = FakeSourceAnnotation.of(WEBHOOK_FQN)
            .with("eventTypes", List.of(CREATED_EVENT, UPDATED_EVENT))
            .with("path", WEBHOOK_PATH)
            .with("selfService", false);

        final WebhookSubscribableConfig config = WebhookSubscribableConfigReader
            .resolve(typeCarrying(webhook, FakeSourceAnnotation.of(EVENTS_FQN)), environment);

        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(config.eventTypes()).containsExactly(CREATED_EVENT, UPDATED_EVENT);
        assertThat(config.path()).isEqualTo(WEBHOOK_PATH);
        assertThat(config.selfService()).isFalse();
    }

    @Test
    void shouldResolveBatchDisabledWhenNoBatchAnnotationPresent() {

        final BatchConfig config = SourceBatchConfigReader.read(typeCarrying());

        assertThat(config.jobs()).isEmpty();
    }

    @Test
    void shouldNameBatchJobsAfterTheDeclaringType() {

        final FakeSourceAnnotation batchImport
            = FakeSourceAnnotation.of(BATCH_IMPORT_FQN).with("format", "JSON").with("chunkSize", CHUNK_SIZE);

        final BatchConfig config = SourceBatchConfigReader.read(typeCarrying(batchImport));

        assertThat(config.jobs()).hasSize(1);
        assertThat(config.jobs().getFirst().kind()).isEqualTo(BatchJobKind.FILE_IMPORT);
        assertThat(config.jobs().getFirst().name()).isEqualTo("VoucherImport");
        assertThat(config.jobs().getFirst().format()).isEqualTo(BatchFormat.JSON);
        assertThat(config.jobs().getFirst().chunkSize()).isEqualTo(CHUNK_SIZE);
    }

    @Test
    void shouldDefaultBatchDrainSourceToKafkaWhenUnset() {

        final FakeSourceAnnotation drain = FakeSourceAnnotation.of(BATCH_DRAIN_FQN).with("destination", ARCHIVE);

        final BatchConfig config = SourceBatchConfigReader.read(typeCarrying(drain));

        assertThat(config.jobs()).hasSize(1);
        assertThat(config.jobs().getFirst().source()).isEqualTo(BatchSource.KAFKA);
        assertThat(config.jobs().getFirst().destination()).isEqualTo(ARCHIVE);
        assertThat(config.jobs().getFirst().chunkSize()).isEqualTo(BatchConfig.DEFAULT_CHUNK_SIZE);
    }

    @Test
    void shouldTolerateAnUnknownWebhookAttributeWhenReading() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation webhook = FakeSourceAnnotation.of(WEBHOOK_FQN).with("futureKnob", "value");

        final WebhookSubscribableConfig config = WebhookSubscribableConfigReader
            .resolve(typeCarrying(webhook, FakeSourceAnnotation.of(EVENTS_FQN)), environment);

        // An annotation gaining a member must stay readable by an older processor rather than failing the build.
        assertThat(config.enabled()).isTrue();
    }
}
