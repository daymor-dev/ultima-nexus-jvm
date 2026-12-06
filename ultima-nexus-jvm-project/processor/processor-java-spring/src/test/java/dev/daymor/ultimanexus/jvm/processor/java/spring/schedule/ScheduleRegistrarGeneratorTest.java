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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ScheduleRegistrarGenerator}, verifying that each
 * cadence maps to the matching neutral factory and that the registration
 * invokes the entity's generated use case.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleRegistrarGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.order";

    /** The blocking registration call. */
    private static final String REGISTER = "scheduledTaskPort.register(";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The sample entity simple name. */
    private static final String ENTITY = "Order";

    /** The scheduled maintenance method name. */
    private static final String EXPIRE = "expireStale";

    /** A cron expression firing nightly at 02:00. */
    private static final String NIGHTLY_CRON = "0 0 2 * * *";

    /** The cadence value meaning "unset". */
    private static final long UNSET = -1;

    /** A positive cadence interval in milliseconds. */
    private static final long INTERVAL = 5_000;

    /** A declared logical schedule name. */
    private static final String DECLARED_NAME = "nightly-expiry";

    /** The generated use-case type for the expiry action. */
    private static final String EXPIRE_USE_CASE = "OrderExpireStaleUseCase";

    /** A second scheduled method used by the ordering fixture. */
    private static final String COMPACT = "compact";

    /** The HTTP method every fixture endpoint declares. */
    private static final String POST = "POST";

    /** The bulk strategy every fixture endpoint declares. */
    private static final String AUTO = "AUTO";

    /** The java.util package the id types come from. */
    private static final String JAVA_UTIL = "java.util";

    /** The id type name shared by the fixtures. */
    private static final String UUID_TYPE = "UUID";

    /** The REST path and table name the fixture entity uses. */
    private static final String ORDERS = "orders";

    private static ActionEndpoint endpoint() {

        return new ActionEndpoint(EXPIRE, POST, "", List.of(), false, "", AUTO);
    }

    private static ActionDescriptor staticAction() {

        return ActionDescriptor.of(EXPIRE, ActionShape.STATIC_QUERY, List.of(), TypeName.INT, endpoint());
    }

    private static ActionDescriptor bulkAction() {

        return ActionDescriptor.of(EXPIRE, ActionShape.BULK_MUTATION, List.of(), ClassName.get(PACKAGE, ENTITY),
            endpoint());
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(ClassName.get(JAVA_UTIL, UUID_TYPE), ClassName.get(JAVA_UTIL, UUID_TYPE))
            .api(CrudOperationSet.all(), ORDERS, PatchInfo.defaults(), ApiMetaConfig.disabled())
            .persistence(ORDERS, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    private static String generate(final ActionDescriptor action, final ScheduleDirective directive) {

        final EntityMetadata metadata = metadata();
        return new ScheduleRegistrarGenerator(metadata, List.of(new ScheduledAction(action, directive)),
            new ActionNaming(metadata), PROCESSOR_NAME, false).generate().toString();
    }

    private static String generateReactive(final ActionDescriptor action, final ScheduleDirective directive) {

        final EntityMetadata metadata = metadata();
        return new ScheduleRegistrarGenerator(metadata, List.of(new ScheduledAction(action, directive)),
            new ActionNaming(metadata), PROCESSOR_NAME, true).generate().toString();
    }

    @Test
    void shouldRegisterThePublisherThroughTheReactiveFormWhenTheEntityIsReactive() {

        final String code = generateReactive(staticAction(),
            new ScheduleDirective(EXPIRE, DECLARED_NAME, NIGHTLY_CRON, UNSET, UNSET, 0, ""));

        assertThat(code).contains("scheduledTaskPort.registerReactive(").doesNotContain(REGISTER);
    }

    @Test
    void shouldRegisterTheRunnableThroughTheBlockingFormWhenTheEntityIsBlocking() {

        final String code
            = generate(staticAction(), new ScheduleDirective(EXPIRE, DECLARED_NAME, NIGHTLY_CRON, UNSET, UNSET, 0, ""));

        assertThat(code).contains(REGISTER).doesNotContain("registerReactive");
    }

    @Test
    void shouldEmitConfigurationBoundToTheSchedulingPort() {

        final String code
            = generate(staticAction(), new ScheduleDirective(EXPIRE, DECLARED_NAME, NIGHTLY_CRON, UNSET, UNSET, 0, ""));

        assertThat(code).as("is a Spring configuration").contains("@Configuration");
        assertThat(code)
            .as("the class is final, so it must opt out of the CGLIB proxying "
                + "@Configuration applies by default — otherwise the context fails to start")
            .contains("proxyBeanMethods = false")
            .contains("final class");
        assertThat(code).as("registers once the context is wired").contains("implements InitializingBean");
        assertThat(code).as("named after the entity").contains("class OrderScheduleRegistrar");
        assertThat(code).as("injects the neutral scheduling port").contains("ScheduledTaskPort scheduledTaskPort");
        assertThat(code).as("injects the generated use case").contains(EXPIRE_USE_CASE);
        assertThat(code).as("registers the task").contains(REGISTER);
    }

    @Test
    void shouldMapCronDeclarationToTheCronFactory() {

        final String code = generate(staticAction(),
            new ScheduleDirective(EXPIRE, DECLARED_NAME, NIGHTLY_CRON, UNSET, UNSET, 0, "Europe/Paris"));

        assertThat(code).as("uses the cron factory with the declared zone")
            .contains("ScheduleDefinition.cron(\""
                + DECLARED_NAME
                + "\", \""
                + NIGHTLY_CRON
                + "\", ZoneId.of(\"Europe/Paris\")")
            .contains("Duration.ZERO");
    }

    @Test
    void shouldFallBackToTheSystemZoneWhenNoneDeclared() {

        final String code
            = generate(staticAction(), new ScheduleDirective(EXPIRE, EXPIRE, NIGHTLY_CRON, UNSET, UNSET, 0, ""));

        assertThat(code).as("no zone declared means the server's zone").contains("ZoneId.systemDefault()");
    }

    @Test
    void shouldMapFixedRateDeclarationToItsFactory() {

        final String code
            = generate(staticAction(), new ScheduleDirective(EXPIRE, EXPIRE, "", INTERVAL, UNSET, INTERVAL, ""));

        assertThat(code).as("uses the fixed-rate factory with millisecond durations")
            .contains("ScheduleDefinition.fixedRate(\""
                + EXPIRE
                + "\", Duration.ofMillis(5000L),"
                + " Duration.ofMillis(5000L))");
    }

    @Test
    void shouldMapFixedDelayDeclarationToItsFactory() {

        final String code = generate(staticAction(), new ScheduleDirective(EXPIRE, EXPIRE, "", UNSET, INTERVAL, 0, ""));

        assertThat(code).as("uses the fixed-delay factory")
            .contains("ScheduleDefinition.fixedDelay(\"" + EXPIRE + "\", Duration.ofMillis(5000L), Duration.ZERO)");
    }

    @Test
    void shouldInvokeStaticUseCaseWithEmptyCommand() {

        final String code
            = generate(staticAction(), new ScheduleDirective(EXPIRE, EXPIRE, NIGHTLY_CRON, UNSET, UNSET, 0, ""));

        assertThat(code).as("a static action takes no command components")
            .contains(".invoke(new OrderExpireStaleCommand())");
    }

    @Test
    void shouldInvokeBulkUseCaseOverTheWholeSet() {

        final String code
            = generate(bulkAction(), new ScheduleDirective(EXPIRE, EXPIRE, NIGHTLY_CRON, UNSET, UNSET, 0, ""));

        assertThat(code).as("a bulk action runs over the match-all filter")
            .contains(".invoke(new OrderExpireStaleCommand(FilterRequest.empty()))");
    }

    @Test
    void shouldRegisterEveryDeclarationInSourceOrder() {

        final EntityMetadata metadata = metadata();
        final ActionDescriptor compact = ActionDescriptor.of(COMPACT, ActionShape.STATIC_QUERY, List.of(), TypeName.INT,
            new ActionEndpoint(COMPACT, POST, "", List.of(), false, "", AUTO));

        final String code = new ScheduleRegistrarGenerator(metadata,
            List.of(
                new ScheduledAction(staticAction(),
                    new ScheduleDirective(EXPIRE, EXPIRE, NIGHTLY_CRON, UNSET, UNSET, 0, "")),
                new ScheduledAction(compact, new ScheduleDirective(COMPACT, COMPACT, "", INTERVAL, UNSET, 0, ""))),
            new ActionNaming(metadata), PROCESSOR_NAME, false).generate().toString();

        assertThat(code).as("both use cases injected").contains(EXPIRE_USE_CASE).contains("OrderCompactUseCase");
        assertThat(code.indexOf("ScheduleDefinition.cron")).as("declaration order preserved")
            .isLessThan(code.indexOf("ScheduleDefinition.fixedRate"));
    }
}
