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
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying how a {@code @StateMachine} entity writes its
 * transitions: the persistence ports a read-only stack still gets, the compare-and-set write, the handler
 * bean, reactive history and internal transitions, exercised through the real Java compiler.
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
class StackProcessorStateMachineSurfaceIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Shared generated-source fragment. */
    private static final String UPDATE_BY_ID_IF = "testOrderOutputPort.updateByIdIf(entity.getId()";

    /** Shared generated-source fragment. */
    private static final String STATE_CONDITION = "FilterCriterion.of(\"status\", Operator.EQ, currentState)";

    /** Shared generated-source fragment. */
    private static final String HANDLER_QUALIFIER = "@Qualifier(\"cancelHandler\")";

    /** Shared generated-source fragment. */
    private static final String HANDLE_CALL = "transitionHandler.handle(";

    /** Shared generated-source fragment. */
    private static final String IMPORT_R2DBC = "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n";

    /** Shared generated-source fragment. */
    private static final String IMPORT_REACTIVE_REST
        = "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n";

    /** Shared generated-source fragment. */
    private static final String REACTIVE_STORE = "@PersistR2dbc\n@ExposeReactiveRest\n";

    /** Shared generated-source fragment. */
    private static final String IMPORT_QUERYABLE = "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n";

    /** Shared generated-source fragment. */
    private static final String QUERYABLE = "@Queryable(hateoas = true)\n";

    /** Shared generated-source fragment. */
    private static final String OUTPUT_PORT = "OutputPort";

    /** Shared generated-source fragment. */
    private static final String STATE_MACHINE = "@StateMachine(field = \"status\")\n";

    /** A type-level cancel transition carrying a handler bean, with history. */
    private static final String HANDLED
        = "@Transition(from = \"DRAFT\", on = \"cancel\", to = \"CANCELLED\", handler = \"cancelHandler\")\n";

    /** An internal type-level cancel beside a public hold transition. */
    private static final String INTERNAL
        = "@Transition(from = \"DRAFT\", on = \"cancel\", to = \"CANCELLED\", internal = true)\n"
            + "@Transition(from = \"DRAFT\", on = \"hold\", to = \"SUBMITTED\")\n";

    /** The diagnostic prefix a refused state machine carries. */
    private static final String STATE_MACHINE_TAG = "@StateMachine";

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

    /** The type-level cancel drive path asserted on transitions controllers. */
    private static final String CANCEL_PATH = "/{id}/cancel";

    /** The reactive action input-port base type asserted on reactive use cases. */
    private static final String REACTIVE_INPUT_PORT_ACTION = "ReactiveInputPortAction";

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

    /** Shared {@code @GenerateStack} + collapsed-DTO + {@code @StateMachine} annotation header. */
    private static final String STACK_HEADER
        = "\n@GenerateStack\n" + "@GenerateDto(mode = GenerateDtoMode.NONE)\n" + STATE_MACHINE;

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
    @DisplayName("Should write a blocking transition only while the row still holds the state it loaded")
    void shouldWriteBlockingTransitionsAsCompareAndSet(@TempDir final Path tempDir) throws IOException {

        final String cancel = generateAndRead(tempDir, ENTITY + CANCEL_USE_CASE);
        assertThat(cancel).contains(UPDATE_BY_ID_IF)
            .contains(STATE_CONDITION)
            .contains("orElseThrow(() -> new TransitionRejectedException(\"Event 'cancel' lost to a concurrent change")
            .doesNotContain("testOrderOutputPort.save(")
            .doesNotContain("getOutputPortSave().save(");
        assertThat(readExisting(CompilationPaths.under(tempDir), ENTITY + SHIP_USE_CASE)).contains(UPDATE_BY_ID_IF)
            .contains(STATE_CONDITION);
    }

    @Test
    @DisplayName("Should write a reactive transition only while the row still holds the state it loaded")
    void shouldWriteReactiveTransitionsAsCompareAndSet(@TempDir final Path tempDir) throws IOException {

        final String cancel = generateReactiveAndRead(tempDir, ENTITY + CANCEL_USE_CASE);
        assertThat(cancel).contains(UPDATE_BY_ID_IF)
            .contains("FilterCriterion.of(\"status\", Operator.EQ, entity.getStatus())")
            .contains(".switchIfEmpty(Mono.error(new TransitionRejectedException(\"Event 'cancel' lost to a concurrent "
                + "change")
            .doesNotContain(".updateById(entity.getId()");
    }

    @Test
    @DisplayName("Should run a transition's handler bean in the blocking use case, before the transaction commits")
    void shouldCallTheTransitionHandlerInTheBlockingUseCase(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, withHistory(lifecycleEntity(HANDLED, false, false))));
        final String content = readExisting(paths, ENTITY + CANCEL_USE_CASE);

        assertThat(content).contains("TransitionHandler<TestOrderEntity> transitionHandler")
            .contains(HANDLER_QUALIFIER)
            .contains("transitionHandler.handle(new TransitionContext<>(entity, saved, \"cancel\", "
                + "CallerNames.of(callerAccessor.getIfAvailable())))")
            // A transition saves the entity it loaded with only the state changed, so it cannot change a
            // reference, which a transition on a grant entity must not do.
            .contains("entity.toBuilder().status(");
        assertThat(content.indexOf("updateByIdIf(")).isLessThan(content.indexOf(HANDLE_CALL));
    }

    @Test
    @DisplayName("Should run a transition's handler bean in the reactive pipeline and write history reactively")
    void shouldCallTheTransitionHandlerAndHistoryInTheReactivePipeline(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, withHistory(lifecycleEntity(HANDLED, true, false))));
        final String content = readExisting(paths, ENTITY + CANCEL_USE_CASE);

        assertThat(content).contains("ReactiveTransitionHandler<TestOrderEntity> transitionHandler")
            .contains(HANDLER_QUALIFIER)
            .contains(
                "ReactorFlow.toFlux(transitionHandler.handle(new TransitionContext<>(entity, saved, \"cancel\", null)))"
                    + ".then()")
            .contains("ReactiveTransitionHistoryPort transitionHistoryPort")
            .contains("ReactorFlow.toFlux(transitionHistoryPort.record(new TransitionRecord(")
            .doesNotContain("boundedElastic")
            .doesNotContain("fromRunnable");
        assertThat(content.indexOf(HANDLE_CALL)).isLessThan(content.indexOf("transitionHistoryPort.record("));
    }

    @Test
    @DisplayName("Should keep an internal transition off the REST surface while its use case stays available")
    void shouldKeepInternalTransitionOffTheWire(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, lifecycleEntity(INTERNAL, false, true)));

        assertThat(readExisting(paths, ENTITY + CANCEL_USE_CASE)).contains(CANCEL_USE_CASE_DECL);
        assertThat(readExisting(paths, ENTITY + TRANSITIONS_CONTROLLER)).doesNotContain(CANCEL_PATH)
            .doesNotContain(CANCEL_USE_CASE);
        assertThat(readExisting(paths, ENTITY + "Transitions")).contains("legal.removeAll(Set.of(\"cancel\"))");
        assertThat(readExisting(paths, ENTITY + "LinkBuilder")).doesNotContain("\"cancel\"");
    }

    @Test
    @DisplayName("Should keep an internal reactive transition off the reactive REST surface")
    void shouldKeepInternalReactiveTransitionOffTheWire(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, lifecycleEntity(INTERNAL, true, true)));

        assertThat(readExisting(paths, ENTITY + CANCEL_USE_CASE)).contains(CANCEL_USE_CASE_DECL);
        assertThat(readExisting(paths, ENTITY + TRANSITIONS_CONTROLLER)).doesNotContain(CANCEL_PATH)
            .doesNotContain(CANCEL_USE_CASE);
    }

    @Test
    @DisplayName("Should refuse internal on a method-backed transition with a clear error")
    void shouldRefuseInternalOnMethodBackedTransition(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String source = SOURCE_PREAMBLE
            + STACK_HEADER
            + RECORD_DECL
            + SUBMIT_METHOD.replace("to = \"SUBMITTED\")", "to = \"SUBMITTED\", internal = true)")
            + RECORD_END;

        final List<String> errors = STACK.compile(paths, writeTestSources(paths, source)).errors();

        assertThat(errors)
            .anyMatch(m -> m.contains("@Transition(internal = true) on method 'submit'") && m.contains("type-level"));
    }

    @Test
    @DisplayName("Should give a read-only state-machine entity the transition write ports and no write route")
    void shouldKeepReadOnlyStateMachineReadOnlyOnTheWire(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeTestSources(paths, readOnlyEntitySource(false));

        final List<String> errors = STACK.compile(paths, sources).errors();
        final String port = readExisting(paths, ENTITY + OUTPUT_PORT);
        final String controller = readExisting(paths, ENTITY + "Controller");

        assertThat(errors).noneMatch(message -> message.contains(STATE_MACHINE_TAG));
        assertThat(port).contains("OutputPortSave").contains("OutputPortUpdateById");
        assertThat(controller).contains("MvcControllerFindById")
            .doesNotContain("MvcControllerSave")
            .doesNotContain("MvcControllerUpdateById");
        assertThat(readExisting(paths, ENTITY + SHIP_USE_CASE)).contains(SHIP_USE_CASE_DECL);
    }

    @Test
    @DisplayName("Should give a read-only reactive state-machine entity the reactive write ports a transition needs")
    void shouldKeepReadOnlyReactiveStateMachineReadOnlyOnTheWire(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeTestSources(paths, readOnlyEntitySource(true));

        final List<String> errors = STACK.compile(paths, sources).errors();
        final String port = readExisting(paths, ENTITY + OUTPUT_PORT);

        assertThat(errors).noneMatch(message -> message.contains(STATE_MACHINE_TAG));
        assertThat(port).contains("ReactiveOutputPortSave").contains("ReactiveOutputPortUpdateById");
        assertThat(readExisting(paths, ENTITY + SHIP_USE_CASE)).contains(REACTIVE_INPUT_PORT_ACTION);
    }

    private static String withHistory(final String source) {

        return source.replace(STATE_MACHINE, "@StateMachine(field = \"status\", history = true)\n");
    }

    private static String lifecycleEntity(final String transitions, final boolean reactive, final boolean queryable) {

        final StringBuilder source = new StringBuilder(SOURCE_PREAMBLE).append(IMPORT_R2DBC)
            .append(IMPORT_REACTIVE_REST)
            .append(IMPORT_QUERYABLE)
            .append(STACK_HEADER);

        if (queryable && !reactive) {

            source.append(QUERYABLE);
        }

        if (reactive) {

            source.append(REACTIVE_STORE);
        }
        return source.append(transitions).append(RECORD_DECL).append(RECORD_END).toString();
    }

    private static String readOnlyEntitySource(final boolean reactive) {

        return lifecycleEntity("", reactive, false)
            .replace(STACK_HEADER,
                "\n@GenerateStack(operations = {CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL})\n"
                    + "@GenerateDto(mode = GenerateDtoMode.NONE)\n@StateMachine(field = \"status\")\n")
            .replace(RECORD_DECL, RECORD_DECL + SUBMIT_METHOD + SHIP_METHOD)
            .replace(SOURCE_PREAMBLE,
                SOURCE_PREAMBLE + "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;\n");
    }

    private static String generateReactiveAndRead(final Path tempDir, final String generatedSimpleName)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, writeTestSources(paths, reactiveEntitySource()));
        return readExisting(paths, generatedSimpleName);
    }

    private static String reactiveEntitySource() {

        return SOURCE_PREAMBLE
            + IMPORT_R2DBC
            + IMPORT_REACTIVE_REST
            + STACK_HEADER
            + "@PersistR2dbc\n"
            + "@ExposeReactiveRest\n"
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

    private static String entitySource() {

        return SOURCE_PREAMBLE
            + IMPORT_QUERYABLE
            + STACK_HEADER
            + QUERYABLE
            + TYPE_LEVEL_CANCEL
            + RECORD_DECL
            + SUBMIT_METHOD
            + SHIP_METHOD
            + RECORD_END;
    }

    private static String statusSource() {

        return PACKAGE_DECL + "public enum TestOrderStatus { DRAFT, SUBMITTED, SHIPPED, CANCELLED }\n";
    }

    private static List<Path> writeTestSources(final CompilationPaths paths, final String entityContent)
        throws IOException {

        final Path entity = paths.writeSource(PACKAGE_PATH + "/" + ENTITY + JAVA_EXT, entityContent);
        final Path status = paths.writeSource(PACKAGE_PATH + "/" + STATUS_NAME + JAVA_EXT, statusSource());
        return List.of(entity, status);
    }
}
