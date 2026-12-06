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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying the lifecycle
 * state-machine surface a {@code @StateMachine} entity generates, exercised
 * end-to-end through the real Java compiler.
 *
 * <p>
 * Asserts on the emitted source content of the transition-table bean, the
 * guarded method-backed use case (graph + guard-predicate enforcement
 * raising {@code TransitionRejectedException}), the transitions controller
 * (the {@code GET /{id}/transitions} query plus the type-level drive
 * endpoint), the type-level transition use case (plain state set), the
 * state-conditional HATEOAS links, and the transition event record.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorStateMachineIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** The record / class body closing line shared by the entity-source builders. */
    private static final String RECORD_END = "}\n";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The annotated test entity simple name. */
    private static final String ENTITY = "TestOrder";

    /** The state-enum source file simple name (without extension). */
    private static final String STATUS_NAME = "TestOrderStatus";

    /** The {@code legalEvents} delegate name asserted on generated sources. */
    private static final String LEGAL_EVENTS = "legalEvents";

    /** The generated guarded ship use-case simple name. */
    private static final String SHIP_USE_CASE = "ShipUseCase";

    /** The generated cancel use-case simple name suffix. */
    private static final String CANCEL_USE_CASE = "CancelUseCase";

    /** The generated transitions-controller simple name suffix. */
    private static final String TRANSITIONS_CONTROLLER = "TransitionsController";

    /** Class-declaration assertion for the generated ship use case. */
    private static final String SHIP_USE_CASE_DECL = "class TestOrderShipUseCase";

    /** Class-declaration assertion for the generated cancel use case. */
    private static final String CANCEL_USE_CASE_DECL = "class TestOrderCancelUseCase";

    /** Class-declaration assertion for the generated transitions controller. */
    private static final String TRANSITIONS_CONTROLLER_DECL = "class TestOrderTransitionsController";

    /** The transition-rejected exception type asserted on guarded use cases. */
    private static final String TRANSITION_REJECTED = "TransitionRejectedException";

    /** The guard predicate negation asserted on the ship use case. */
    private static final String SHIP_GUARD = "!source.paid()";

    /** The cancel target-state set asserted on the cancel use case. */
    private static final String CANCEL_STATE_SET = ".status(TestOrderStatus.CANCELLED)";

    /** The {@code @RestController} stereotype asserted on transitions controllers. */
    private static final String REST_CONTROLLER = "@RestController";

    /** The transitions query path asserted on transitions controllers. */
    private static final String TRANSITIONS_PATH = "/{id}/transitions";

    /** The type-level cancel drive path asserted on transitions controllers. */
    private static final String CANCEL_PATH = "/{id}/cancel";

    /** The reactive action input-port base type asserted on reactive use cases. */
    private static final String REACTIVE_INPUT_PORT_ACTION = "ReactiveInputPortAction";

    /** The Reactor-to-Flow bridge asserted on reactive use cases. */
    private static final String PUBLISHER_TO_FLOW = "toFlow";

    /** The {@code package} declaration shared by every emitted source. */
    private static final String PACKAGE_DECL = "package test.model;\n\n";

    /** Shared package declaration + common imports for the test entity sources. */
    private static final String SOURCE_PREAMBLE = PACKAGE_DECL
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.StateMachine;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Transition;\n";

    /** The collapsed-DTO and {@code @StateMachine} annotations every entity source here declares. */
    private static final String NO_DTO_STATE_MACHINE
        = "@GenerateDto(mode = GenerateDtoMode.NONE)\n" + "@StateMachine(field = \"status\")\n";

    /** The imports of the reactive store and transport annotations. */
    private static final String R2DBC_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n";

    /** The reactive store and transport annotations. */
    private static final String R2DBC_ANNOTATIONS = "@PersistR2dbc\n" + "@ExposeReactiveRest\n";

    /** Shared {@code @GenerateStack} + collapsed-DTO + {@code @StateMachine} annotation header. */
    private static final String STACK_HEADER = "\n@GenerateStack\n" + NO_DTO_STATE_MACHINE;

    /** The shared {@code TestOrder} record declaration line. */
    private static final String RECORD_DECL
        = "public record TestOrder(@Nullable UUID id, TestOrderStatus status, boolean paid) {\n";

    /** A method/record closing brace line. */
    private static final String CLOSE_BRACE = "    }\n";

    /** The shared type-level {@code cancel} transition declaration. */
    private static final String TYPE_LEVEL_CANCEL
        = "@Transition(from = \"DRAFT\", on = \"cancel\", to = \"CANCELLED\")\n";

    /** The shared {@code submit} transition method body. */
    private static final String SUBMIT_METHOD = "\n    @Transition(from = \"DRAFT\", to = \"SUBMITTED\")\n"
        + "    public TestOrder submit() {\n"
        + "        return new TestOrder(id, TestOrderStatus.SUBMITTED, paid);\n"
        + CLOSE_BRACE;

    /** The shared guarded {@code ship} transition method body. */
    private static final String SHIP_METHOD
        = "\n    @Transition(from = \"SUBMITTED\", to = \"SHIPPED\", guard = \"paid\")\n"
            + "    public TestOrder ship() {\n"
            + "        return new TestOrder(id, TestOrderStatus.SHIPPED, paid);\n"
            + CLOSE_BRACE;

    @Test
    @DisplayName("Should generate the transition-table bean from @StateMachine")
    void shouldGenerateTransitionTableBean(@TempDir final Path tempDir) throws IOException {

        final String content = generateAndRead(tempDir, ENTITY + "Transitions");
        assertThat(content).contains("class TestOrderTransitions")
            .contains("@Component")
            .contains("TransitionTable")
            .contains(".add(TestOrderStatus.DRAFT, \"submit\", TestOrderStatus.SUBMITTED)")
            .contains(".add(TestOrderStatus.SUBMITTED, \"ship\", TestOrderStatus.SHIPPED)")
            .contains(".add(TestOrderStatus.DRAFT, \"cancel\", TestOrderStatus.CANCELLED)")
            .contains(LEGAL_EVENTS)
            .contains("permits");
    }

    @Test
    @DisplayName("Should weave the lifecycle guard into the method-backed transition use case")
    void shouldWeaveGuardIntoMethodBackedUseCase(@TempDir final Path tempDir) throws IOException {

        final String content = generateAndRead(tempDir, ENTITY + SHIP_USE_CASE);
        assertThat(content).contains(SHIP_USE_CASE_DECL)
            .contains("permits(currentState, \"ship\")")
            .contains(TRANSITION_REJECTED)
            .contains(SHIP_GUARD);
    }

    @Test
    @DisplayName("Should generate the transitions controller with the query and the type-level drive endpoint")
    void shouldGenerateTransitionsController(@TempDir final Path tempDir) throws IOException {

        final String content = generateAndRead(tempDir, ENTITY + TRANSITIONS_CONTROLLER);
        assertThat(content).contains(TRANSITIONS_CONTROLLER_DECL)
            .contains(REST_CONTROLLER)
            .contains(TRANSITIONS_PATH)
            .contains(LEGAL_EVENTS)
            .contains(CANCEL_PATH);
    }

    @Test
    @DisplayName("Should generate the type-level transition use case performing a plain state set")
    void shouldGenerateTypeLevelUseCase(@TempDir final Path tempDir) throws IOException {

        final String content = generateAndRead(tempDir, ENTITY + CANCEL_USE_CASE);
        assertThat(content).contains(CANCEL_USE_CASE_DECL)
            .contains("permits(currentState, \"cancel\")")
            .contains(CANCEL_STATE_SET);
    }

    @Test
    @DisplayName("Should emit state-conditional transition links into the link builder")
    void shouldEmitTransitionLinks(@TempDir final Path tempDir) throws IOException {

        final String content = generateAndRead(tempDir, ENTITY + "LinkBuilder");
        assertThat(content).contains("transitionLinks").contains("case DRAFT ->").contains("\"submit\"");
    }

    @Test
    @DisplayName("Should reject @StateMachine on a store-free @CallHttp entity with a clear error")
    void shouldRejectStateMachineOnStoreFreeOutput(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeTestSources(paths, httpOutputEntitySource());

        final List<String> errors = STACK.compile(paths, sources).errors();

        assertThat(errors)
            .anyMatch(m -> m.contains("@StateMachine on entity TestOrder") && m.contains("relational store"));
    }

    @Test
    @DisplayName("Should drive a transition over messaging when @ExposeMessaging is paired with a JPA store")
    void shouldDriveTransitionOverMessaging(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeTestSources(paths, messagingEntitySource());

        final List<String> errors = STACK.compile(paths, sources).errors();
        final Path consumers = paths.generated(PACKAGE_PATH + "/" + ENTITY + "MessageConsumers" + JAVA_EXT);

        assertThat(errors).noneMatch(message -> message.contains("@StateMachine"));
        assertThat(consumers).exists();
        assertThat(Files.readString(consumers)).contains("SubmitUseCase").contains(SHIP_USE_CASE);
    }

    @Test
    @DisplayName("Should generate a reactive type-level transition use case over the reactive ports")
    void shouldGenerateReactiveTypeLevelUseCase(@TempDir final Path tempDir) throws IOException {

        final String content = generateReactiveAndRead(tempDir, ENTITY + CANCEL_USE_CASE);
        assertThat(content).contains(CANCEL_USE_CASE_DECL)
            .contains(REACTIVE_INPUT_PORT_ACTION)
            .contains("permits(entity.getStatus(), \"cancel\")")
            .contains(TRANSITION_REJECTED)
            .contains(CANCEL_STATE_SET)
            .contains(PUBLISHER_TO_FLOW)
            .contains("toFlux");
    }

    @Test
    @DisplayName("Should weave the lifecycle guard into the reactive method-backed transition use case")
    void shouldWeaveGuardIntoReactiveMethodBackedUseCase(@TempDir final Path tempDir) throws IOException {

        final String content = generateReactiveAndRead(tempDir, ENTITY + SHIP_USE_CASE);
        assertThat(content).contains(SHIP_USE_CASE_DECL)
            .contains(REACTIVE_INPUT_PORT_ACTION)
            .contains("permits(entity.getStatus(), \"ship\")")
            .contains(SHIP_GUARD)
            .contains(TRANSITION_REJECTED)
            .contains("flatMap")
            .contains(PUBLISHER_TO_FLOW);
    }

    @Test
    @DisplayName("Should generate the reactive transitions controller with reactive drive and query endpoints")
    void shouldGenerateReactiveTransitionsController(@TempDir final Path tempDir) throws IOException {

        final String content = generateReactiveAndRead(tempDir, ENTITY + TRANSITIONS_CONTROLLER);
        assertThat(content).contains(TRANSITIONS_CONTROLLER_DECL)
            .contains(REST_CONTROLLER)
            .contains(TRANSITIONS_PATH)
            .contains(CANCEL_PATH)
            .contains("/{id}/ship")
            .contains("Mono<")
            .contains(LEGAL_EVENTS);
    }

    @Test
    void shouldFulfilTheOwnedWritePortOfAnInternalSaveStateMachineOnR2dbc(@TempDir final Path tempDir)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String source = SOURCE_PREAMBLE
            + "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;\n"
            + R2DBC_IMPORTS
            + "\n@GenerateStack(operations = {CrudOperation.SAVE_INTERNAL, CrudOperation.FIND_BY_ID, "
            + "CrudOperation.FIND_ALL})\n"
            + NO_DTO_STATE_MACHINE
            + R2DBC_ANNOTATIONS
            + "@OwnedBy(\"owner\")\n"
            + TYPE_LEVEL_CANCEL
            + "public record TestOrder(@Nullable UUID id, @Nullable String owner, TestOrderStatus status) {\n"
            + RECORD_END;

        STACK.compile(paths, writeTestSources(paths, source));

        final String adapter = readExisting(paths, ENTITY + "PersistenceAdapter");
        assertThat(adapter).as("the transition writes through the owned port, which carries all three by-id writes")
            .contains("deleteById(final OwnershipScope scope")
            .contains("existsById(final OwnershipScope scope")
            .contains("updateById(final OwnershipScope scope");
        assertThat(readExisting(paths, ENTITY + "OutputPort")).contains("ReactiveOutputPortWriteByIdOwned");
        assertThat(readExisting(paths, ENTITY + "Service")).contains("ReactiveServiceSaveOwned");
    }

    private static String generateReactiveAndRead(final Path tempDir, final String generatedSimpleName)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, reactiveEntitySource()));
        return readExisting(paths, generatedSimpleName);
    }

    private static String reactiveEntitySource() {

        return SOURCE_PREAMBLE
            + R2DBC_IMPORTS
            + STACK_HEADER
            + R2DBC_ANNOTATIONS
            + TYPE_LEVEL_CANCEL
            + RECORD_DECL
            + SUBMIT_METHOD
            + SHIP_METHOD
            + RECORD_END;
    }

    private static String generateAndRead(final Path tempDir, final String generatedSimpleName) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, entitySource()));
        return readExisting(paths, generatedSimpleName);
    }

    private static String readExisting(final CompilationPaths paths, final String generatedSimpleName)
        throws IOException {

        final String relativePath = PACKAGE_PATH + "/" + generatedSimpleName + JAVA_EXT;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }

    private static String messagingEntitySource() {

        return SOURCE_PREAMBLE
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
            + STACK_HEADER
            + "@ExposeMessaging\n"
            + RECORD_DECL
            + SUBMIT_METHOD
            + SHIP_METHOD
            + RECORD_END;
    }

    private static String entitySource() {

        return SOURCE_PREAMBLE
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + STACK_HEADER
            + "@Queryable(hateoas = true)\n"
            + TYPE_LEVEL_CANCEL
            + RECORD_DECL
            + SUBMIT_METHOD
            + SHIP_METHOD
            + RECORD_END;
    }

    private static String statusSource() {

        return PACKAGE_DECL + "public enum TestOrderStatus { DRAFT, SUBMITTED, SHIPPED, CANCELLED }\n";
    }

    private static String httpOutputEntitySource() {

        return SOURCE_PREAMBLE
            + "import dev.daymor.ultimanexus.jvm.annotation.CallHttp;\n"
            + STACK_HEADER
            + "@CallHttp(service = \"orders\", path = \"/orders\")\n"
            + RECORD_DECL
            + SUBMIT_METHOD
            + RECORD_END;
    }

    private static List<Path> writeTestSources(final CompilationPaths paths, final String entityContent)
        throws IOException {

        final Path entity = paths.writeSource(PACKAGE_PATH + "/" + ENTITY + JAVA_EXT, entityContent);
        final Path status = paths.writeSource(PACKAGE_PATH + "/" + STATUS_NAME + JAVA_EXT, statusSource());
        return List.of(entity, status);
    }
}
