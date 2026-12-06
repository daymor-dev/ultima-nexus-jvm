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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SagaDefinitionGenerator}.
 *
 * <p>
 * These assert the shape of the emitted source. They deliberately do not
 * claim it compiles — only building an application against the processor
 * shows that — so the example project's functional tests remain the proof
 * that the generated saga actually runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SagaDefinitionGeneratorTest {

    /** The package the generated class is emitted into. */
    private static final String PACKAGE = "com.example";

    /** The user's saga class's simple name. */
    private static final String SAGA_CLASS = "PlaceOrder";

    /** The saga's stable log name. */
    private static final String SAGA_NAME = "place-order";

    /** The compensatable step's log name. */
    private static final String RESERVE_NAME = "reserve-stock";

    /** The compensatable step's method name. */
    private static final String RESERVE_METHOD = "reserveStock";

    /** The pivot step's log name. */
    private static final String CAPTURE_NAME = "capture-payment";

    /** The retriable step's log name. */
    private static final String SHIP_NAME = "schedule-shipping";

    /** The compensatable step declared by the fixtures. */
    private static final SagaStepDescriptor RESERVE = new SagaStepDescriptor(RESERVE_NAME, RESERVE_METHOD,
        "releaseStock", "COMPENSATABLE", 0, new SagaStepDescriptor.MethodShape(List.of(param("sku")), true),
        new SagaStepDescriptor.MethodShape(List.of(param(RESERVE_NAME)), false));

    /** The pivot step declared by the fixtures. */
    private static final SagaStepDescriptor CAPTURE
        = new SagaStepDescriptor(CAPTURE_NAME, "capturePayment", "", "PIVOT", 1,
            new SagaStepDescriptor.MethodShape(List.of(param("orderId")), true), SagaStepDescriptor.MethodShape.none());

    /** The retriable step declared by the fixtures. */
    private static final SagaStepDescriptor SHIP = new SagaStepDescriptor(SHIP_NAME, "scheduleShipping", "",
        "RETRIABLE", 2, SagaStepDescriptor.MethodShape.none(), SagaStepDescriptor.MethodShape.none());

    /**
     * Returns a String parameter read under the given context key.
     *
     * @param  contextKey the key the value is published under.
     * @return            the parameter.
     */
    private static SagaStepDescriptor.MethodShape.Parameter param(final String contextKey) {

        return new SagaStepDescriptor.MethodShape.Parameter(contextKey, "java.lang.String");
    }

    /**
     * Returns the source generated for the given steps.
     *
     * @param  steps the steps to emit.
     * @return       the generated source.
     */
    private static String generate(final List<SagaStepDescriptor> steps) {

        return new SagaDefinitionGenerator(PACKAGE, SAGA_CLASS, SAGA_NAME, steps).generate().toString();
    }

    @Test
    void shouldEmitOneConfigurationClassNamedAfterTheSaga() {

        assertThat(generate(List.of(CAPTURE))).contains("class PlaceOrderSagaConfig").contains("@Configuration");
    }

    @Test
    void shouldLeaveTheConfigurationClassExtendableSoSpringCanProxyIt() {

        assertThat(generate(List.of(CAPTURE))).doesNotContain("final class PlaceOrderSagaConfig");
    }

    @Test
    void shouldPairEachCompensatableStepWithItsNamedCompensation() {

        assertThat(generate(List.of(RESERVE))).contains("SagaStep.compensatable(\"reserve-stock\"")
            .contains("saga.releaseStock(");
    }

    @Test
    void shouldEmitThePivotStepThroughThePivotFactory() {

        assertThat(generate(List.of(CAPTURE))).contains("SagaStep.pivot(\"capture-payment\"");
    }

    @Test
    void shouldEmitTheRetriableStepThroughTheRetriableFactory() {

        assertThat(generate(List.of(SHIP))).contains("SagaStep.retriable(\"schedule-shipping\"");
    }

    @Test
    void shouldPublishTheReturnedValueUnderTheStepName() {

        assertThat(generate(List.of(RESERVE))).contains("context.with(\"reserve-stock\", saga.reserveStock(");
    }

    @Test
    void shouldReturnTheContextUnchangedForTheStepReturningNothing() {

        assertThat(generate(List.of(SHIP))).contains("saga.scheduleShipping(); return context;");
    }

    @Test
    void shouldReadEachParameterAtItsDeclaredTypeRatherThanAsObject() {

        assertThat(generate(List.of(RESERVE))).contains("context.require(\"sku\", java.lang.String.class)");
    }

    @Test
    void shouldEmitEveryStepInTheGivenOrder() {

        final String source = generate(List.of(RESERVE, CAPTURE, SHIP));

        assertThat(source.indexOf(RESERVE_NAME)).isLessThan(source.indexOf(CAPTURE_NAME));
        assertThat(source.indexOf(CAPTURE_NAME)).isLessThan(source.indexOf(SHIP_NAME));
    }

    @Test
    void shouldTakeTheUserSagaAsTheBeanMethodParameter() {

        assertThat(generate(List.of(CAPTURE))).contains("SagaDefinition placeOrderDefinition(final PlaceOrder saga)");
    }
}
