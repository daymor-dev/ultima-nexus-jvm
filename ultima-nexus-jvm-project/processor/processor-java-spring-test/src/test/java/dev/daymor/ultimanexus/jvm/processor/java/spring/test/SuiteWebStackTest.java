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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests which web stack a generated suite boots and how it states it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SuiteWebStackTest {

    /** The annotation the suites carry. */
    private static final String SPRING_BOOT_TEST = "org.springframework.boot.test.context.SpringBootTest";

    /** A blocking REST entity over JPA. */
    private static final AdapterPlan SERVLET_REST
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

    /** A reactive REST entity over R2DBC. */
    private static final AdapterPlan REACTIVE_REST
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

    /** The package of the fixture application. */
    private static final String APP_PACKAGE = "com.example.shop.";

    /** A reactive entity of the fixture application. */
    private static final String LEDGER = "Ledger";

    /** Another reactive entity of the fixture application. */
    private static final String FOLIO = "Folio";

    /** The annotations' package. */
    private static final String ANNOTATIONS = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The reactive controller annotation. */
    private static final String EXPOSE_REACTIVE_REST = ANNOTATIONS + "ExposeReactiveRest";

    /** The blocking controller annotation. */
    private static final String EXPOSE_REST = ANNOTATIONS + "ExposeRest";

    @Test
    void shouldBootTheReactiveStackWhenTheEntityIsServedByTheReactiveController() {

        // Act
        final SuiteWebStack stack = SuiteWebStack.servingEntity(REACTIVE_REST);

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.REACTIVE);
    }

    @Test
    void shouldBootTheServletStackWhenTheEntityIsServedByTheBlockingController() {

        // Act
        final SuiteWebStack stack = SuiteWebStack.servingEntity(SERVLET_REST);

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.SERVLET);
    }

    @Test
    void shouldBootTheReactiveStackWhenTheEntityDeclaresBothControllers() {

        // Arrange
        final AdapterPlan both = new AdapterPlan(EnumSet.of(InputAdapterKind.REST, InputAdapterKind.REACTIVE_REST),
            EnumSet.of(OutputAdapterKind.R2DBC));

        // Act
        final SuiteWebStack stack = SuiteWebStack.servingEntity(both);

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.REACTIVE);
    }

    @Test
    void shouldBootTheServletStackWhenTheBlockingControllerServesTheReactiveStore() {

        // Arrange
        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.R2DBC));

        // Act
        final SuiteWebStack stack = SuiteWebStack.servingEntity(plan);

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.SERVLET);
    }

    @Test
    void shouldFollowTheEntityStackWhenNoControllerServesIt() {

        // Arrange
        final AdapterPlan reactiveMessaging
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC));
        final AdapterPlan graphQlOverR2dbc
            = new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.R2DBC));
        final AdapterPlan blockingMessaging
            = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA));

        // Act
        final List<SuiteWebStack> stacks = List.of(SuiteWebStack.servingEntity(reactiveMessaging),
            SuiteWebStack.servingEntity(graphQlOverR2dbc), SuiteWebStack.servingEntity(blockingMessaging));

        // Assert
        assertThat(stacks).containsExactly(SuiteWebStack.REACTIVE, SuiteWebStack.REACTIVE, SuiteWebStack.SERVLET);
    }

    @Test
    void shouldBootTheServletStackForTheViews() {

        // Act
        final SuiteWebStack stack = SuiteWebStack.servingViews();

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.SERVLET);
    }

    @Test
    void shouldBootTheApplicationReactiveOnlyWhenEveryEntityIsServedReactively() {

        // Act
        final SuiteWebStack allReactive = SuiteWebStack
            .servingApplication(List.of(SuiteWebStack.REACTIVE, SuiteWebStack.REACTIVE), DefaultPersistence.JPA);
        final SuiteWebStack mixed = SuiteWebStack
            .servingApplication(List.of(SuiteWebStack.REACTIVE, SuiteWebStack.SERVLET), DefaultPersistence.R2DBC);

        // Assert
        assertThat(allReactive).isEqualTo(SuiteWebStack.REACTIVE);
        assertThat(mixed).isEqualTo(SuiteWebStack.SERVLET);
    }

    @Test
    void shouldFollowTheBuildDefaultWhenTheApplicationDeclaresNoEntity() {

        // Act
        final SuiteWebStack reactiveBuild = SuiteWebStack.servingApplication(List.of(), DefaultPersistence.R2DBC);
        final SuiteWebStack blockingBuild = SuiteWebStack.servingApplication(List.of(), DefaultPersistence.JPA);

        // Assert
        assertThat(reactiveBuild).isEqualTo(SuiteWebStack.REACTIVE);
        assertThat(blockingBuild).isEqualTo(SuiteWebStack.SERVLET);
    }

    @Test
    void shouldBootTheApplicationReactiveWhenEveryEntityItNestsIsServedReactively() {

        // Arrange
        final FakeSourceType application = application().withNestedType(entity(LEDGER, EXPOSE_REACTIVE_REST))
            .withNestedType(entity(FOLIO, EXPOSE_REACTIVE_REST))
            .withNestedType(FakeSourceType.of(APP_PACKAGE + "Status", SourceShape.ENUM, List.of(), List.of()));

        // Act
        final SuiteWebStack stack
            = SuiteWebStack.servingApplication(application, List.of(application), new FakeSourceEnvironment());

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.REACTIVE);
    }

    @Test
    void shouldBootTheApplicationOnTheServletStackWhenAnEntityBesideItIsServedOnIt() {

        // Arrange
        final FakeSourceType application = application().withNestedType(entity("Voucher", EXPOSE_REACTIVE_REST));
        final FakeSourceType beside = entity("Invoice", EXPOSE_REST);
        final FakeSourceType notTested
            = FakeSourceType.of(APP_PACKAGE + "Helper", SourceShape.CONCRETE_CLASS, List.of(), List.of());

        // Act
        final SuiteWebStack mixed
            = SuiteWebStack.servingApplication(application, List.of(application, beside), new FakeSourceEnvironment());
        final SuiteWebStack untested = SuiteWebStack.servingApplication(application, List.of(application, notTested),
            new FakeSourceEnvironment());

        // Assert
        assertThat(mixed).isEqualTo(SuiteWebStack.SERVLET);
        assertThat(untested).isEqualTo(SuiteWebStack.REACTIVE);
    }

    @Test
    void shouldBootTheApplicationOnTheServletStackWhenItDeclaresViews() {

        // Arrange
        final FakeSourceType withFrontend = application().withNestedType(entity(LEDGER, EXPOSE_REACTIVE_REST)
            .withAnnotation(FakeSourceAnnotation.of(ANNOTATIONS + "GenerateFrontend")));
        final FakeSourceType withPage = application().withNestedType(entity(FOLIO, EXPOSE_REACTIVE_REST));
        final FakeSourceType page
            = FakeSourceType.of(APP_PACKAGE + "Welcome", SourceShape.CONCRETE_CLASS, List.of(), List.of())
                .withAnnotation(FakeSourceAnnotation.of(GenerateTestsConfig.ANNOTATION_FQN))
                .withAnnotation(FakeSourceAnnotation.of(ANNOTATIONS + "GeneratePage"));

        // Act
        final SuiteWebStack frontend
            = SuiteWebStack.servingApplication(withFrontend, List.of(withFrontend), new FakeSourceEnvironment());
        final SuiteWebStack pages
            = SuiteWebStack.servingApplication(withPage, List.of(withPage, page), new FakeSourceEnvironment());

        // Assert
        assertThat(frontend).isEqualTo(SuiteWebStack.SERVLET);
        assertThat(pages).isEqualTo(SuiteWebStack.SERVLET);
    }

    @Test
    void shouldBootTheApplicationOnTheBuildDefaultWhenItDeclaresNoEntity() {

        // Arrange
        final FakeSourceType application = application();
        final FakeSourceEnvironment reactiveBuild
            = FakeSourceEnvironment.builder().withOption(DefaultPersistence.OPTION, "r2dbc").build();

        // Act
        final SuiteWebStack stack = SuiteWebStack.servingApplication(application, List.of(application), reactiveBuild);

        // Assert
        assertThat(stack).isEqualTo(SuiteWebStack.REACTIVE);
    }

    @Test
    void shouldStateTheStackAsAnInlineSpringBootTestProperty() {

        // Act
        final String mock = SuiteWebStack.REACTIVE.springBootTest().build().toString();
        final String server = SuiteWebStack.SERVLET.springBootTestOnRandomPort().build().toString();

        // Assert
        assertThat(mock)
            .isEqualTo("@" + SPRING_BOOT_TEST + "(properties = \"spring.main.web-application-type=reactive\")");
        assertThat(server).contains("properties = \"spring.main.web-application-type=servlet\"")
            .contains("webEnvironment = " + SPRING_BOOT_TEST + ".WebEnvironment.RANDOM_PORT");
    }

    @Test
    void shouldBootTheBenchmarkOnTheStackThroughTheCommandLine() {

        // Act
        final String method = SuiteWebStack.REACTIVE.benchmarkArguments().toString();

        // Assert
        assertThat(method).contains("protected java.lang.String[] getExtraApplicationArgs()")
            .contains("return new String[] {\"--spring.main.web-application-type=reactive\"};");
    }

    private static FakeSourceType application() {

        return FakeSourceType.of(APP_PACKAGE + "ShopApplication", SourceShape.CONCRETE_CLASS, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of(GenerateApplicationLocator.GENERATE_APPLICATION_FQN));
    }

    private static FakeSourceType entity(final String name, final String transport) {

        return FakeSourceType.of(APP_PACKAGE + name, SourceShape.RECORD, List.of("label"), List.of())
            .withAnnotation(FakeSourceAnnotation.of(GenerateTestsConfig.ANNOTATION_FQN))
            .withAnnotation(FakeSourceAnnotation.of(transport));
    }
}
