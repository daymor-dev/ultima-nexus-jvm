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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineActionFixtures;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveActionControllerGenerator}: the route, the HTTP contract and the documented
 * responses of each action shape on the reactive stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveActionControllerGeneratorTest {

    /** The documented not-found response. */
    private static final String NOT_FOUND = "responseCode = \"404\"";

    /** The documented key-reuse refusal. */
    private static final String UNPROCESSABLE = "responseCode = \"422\"";

    /** The simple name of the replay marker. */
    private static final String MARKER = "Idempotent";

    /** The replay header. */
    private static final String KEY_HEADER = "Idempotency-Key";

    /** The documented conflict response. */
    private static final String CONFLICT = "responseCode = \"409\"";

    /** The role the secured probe action requires. */
    private static final String ADMIN = "ADMIN";

    /** The probe action's method. */
    private static final String RETITLE = "retitle";

    /** The probe entity type. */
    private static final ClassName ORDER = ClassName.get("com.example", "Order");

    /** The POST verb. */
    private static final String POST = "POST";

    /** The default bulk strategy name. */
    private static final String AUTO = "AUTO";

    /** The mapping of an instance action served with {@code POST}. */
    private static final String POST_MAPPING = "@PostMapping(\"/{id}/retitle\")";

    /** The reactive REST package holding the {@code @Idempotent} marker. */
    private static final String REACTIVE_REST_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest";

    /** The probe entity's route. */
    private static final String ORDERS = "/orders";

    @Test
    void shouldServeAnInstanceActionOnTheIdRouteAndAnswerOkWithTheResult() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.SELF_MUTATION);

        assertThat(source).contains("@RequestMapping(\"/orders\")")
            .contains(POST_MAPPING)
            .contains("Mono<ResponseEntity<Order>> retitle(@PathVariable UUID id)")
            .contains("ReactorFlow.toFlux(orderRetitleUseCase.invoke(new OrderRetitleCommand(id))).next()")
            .contains(".map(ResponseEntity::ok)");
    }

    @Test
    void shouldAnswerNoContentWithoutCachingWhenActionIsVoid() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.VOID);

        assertThat(source).contains("Mono<ResponseEntity<Void>>")
            .contains("ResponseEntity.noContent().cacheControl(CacheControl.noStore()).<Void>build()")
            .contains("@ApiResponse(responseCode = \"204\"");
    }

    @Test
    void shouldAnswerCreatedWithLocationWhenActionIsStaticFactory() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.STATIC_FACTORY);

        assertThat(source).contains("@PostMapping(\"/retitle\")")
            .contains("retitle(ServerHttpRequest request)")
            .contains("ActionLocation.of(request.getURI(), \"retitle\", entity.getId())")
            .contains("ResponseEntity.created(")
            .contains("@ApiResponse(responseCode = \"201\"")
            .doesNotContain("@PathVariable");
    }

    @Test
    void shouldBindTheTypedFilterAndAnswerTheBulkResultWhenActionIsBulk() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.BULK_MUTATION);

        assertThat(source).contains("@ModelAttribute OrderFilterRequest filter")
            .contains("new OrderRetitleCommand(filter.toFilterRequest())")
            .contains("Mono<ResponseEntity<BulkResult<Order>>>")
            .contains("@ApiResponse(responseCode = \"422\"");
    }

    @Test
    void shouldDocumentNotFoundOnlyForAnInstanceAction() {

        assertThat(source(StateMachineActionFixtures.plainOrder(), ActionShape.SELF_MUTATION)).contains(NOT_FOUND);
        assertThat(source(StateMachineActionFixtures.plainOrder(), ActionShape.STATIC_QUERY)).doesNotContain(NOT_FOUND);
    }

    @Test
    void shouldDocumentConflictWhenWritingActionBelongsToStateMachineEntity() {

        assertThat(source(StateMachineActionFixtures.stateMachineOrder(), ActionShape.SELF_MUTATION))
            .contains(CONFLICT);
        assertThat(source(StateMachineActionFixtures.plainOrder(), ActionShape.SELF_MUTATION)).doesNotContain(CONFLICT);
    }

    @Test
    void shouldRequireTheDeclaredRolesAndDocumentUnauthorizedAndForbiddenWhenSecurityIsOn() {

        final EntityMetadata metadata = StateMachineActionFixtures.securedOrder();
        final ActionDescriptor action = ActionDescriptor.of(RETITLE, ActionShape.SELF_MUTATION, List.of(), ORDER,
            new ActionEndpoint(RETITLE, POST, "", List.of(ADMIN), false, "", AUTO));

        final String source = generate(metadata, action);

        assertThat(source).contains("@PreAuthorize")
            .contains(ADMIN)
            .contains("responseCode = \"401\"")
            .contains("responseCode = \"403\"");
    }

    @Test
    void shouldServeEachDeclaredVerbWithItsOwnMapping() {

        assertThat(withVerb("GET")).contains("@GetMapping(\"/{id}/retitle\")");
        assertThat(withVerb("PUT")).contains("@PutMapping(\"/{id}/retitle\")");
        assertThat(withVerb("PATCH")).contains("@PatchMapping(\"/{id}/retitle\")").doesNotContain("@PostMapping");
        assertThat(withVerb("DELETE")).contains("@DeleteMapping(\"/{id}/retitle\")");
        assertThat(withVerb(POST)).contains(POST_MAPPING);
    }

    @Test
    void shouldNameTheControllerAfterTheEntity() {

        assertThat(ReactiveActionControllerGenerator.controllerSimpleName(StateMachineActionFixtures.plainOrder()))
            .isEqualTo("OrderActionController");
        assertThat(ORDERS).isEqualTo(StateMachineActionFixtures.plainOrder().restPath());
    }

    @Test
    void shouldStampTheReactiveMarkerAndDocumentTheKeyOnAnIdempotentActionThatPersistsItsResult() {

        for (final ActionShape shape: List.of(ActionShape.SELF_MUTATION, ActionShape.STATIC_FACTORY,
            ActionShape.BULK_MUTATION)) {

            final String source = idempotent(shape);

            assertThat(source).as(shape.name())
                .contains("@Idempotent")
                .contains("name = \"" + KEY_HEADER + "\"")
                .contains("import " + REACTIVE_REST_PACKAGE + ".Idempotent;")
                .doesNotContain("web.mvc.idempotency");
        }
    }

    @Test
    void shouldDocumentKeyReuseRefusalOnlyOnAnIdempotentAction() {

        assertThat(idempotent(ActionShape.SELF_MUTATION)).contains(UNPROCESSABLE)
            .contains("Idempotency-Key was already used");
        assertThat(source(StateMachineActionFixtures.plainOrder(), ActionShape.SELF_MUTATION))
            .doesNotContain(UNPROCESSABLE);
    }

    @Test
    void shouldStampNoMarkerOnAnIdempotentActionThatWritesNothing() {

        for (final ActionShape shape: List.of(ActionShape.VOID, ActionShape.QUERY, ActionShape.STATIC_QUERY)) {

            assertThat(idempotent(shape)).as(shape.name()).doesNotContain(MARKER).doesNotContain(KEY_HEADER);
        }
    }

    @Test
    void shouldStampNoMarkerOnAnActionThatIsNotIdempotent() {

        assertThat(source(StateMachineActionFixtures.plainOrder(), ActionShape.SELF_MUTATION)).doesNotContain(MARKER)
            .doesNotContain(KEY_HEADER);
    }

    private static String idempotent(final ActionShape shape) {

        return generate(StateMachineActionFixtures.plainOrder(), ActionDescriptor.of(RETITLE, shape, List.of(), ORDER,
            new ActionEndpoint(RETITLE, POST, "", List.of(), true, "", AUTO)));
    }

    private static String withVerb(final String verb) {

        return generate(StateMachineActionFixtures.plainOrder(), ActionDescriptor.of(RETITLE, ActionShape.SELF_MUTATION,
            List.of(), ORDER, new ActionEndpoint(RETITLE, verb, "", List.of(), false, "", AUTO)));
    }

    private static String source(final EntityMetadata metadata, final ActionShape shape) {

        return generate(metadata, StateMachineActionFixtures.action(RETITLE, shape));
    }

    private static String generate(final EntityMetadata metadata, final ActionDescriptor action) {

        return new ReactiveActionControllerGenerator(metadata, List.of(action), new ActionNaming(metadata),
            StateMachineActionFixtures.PROCESSOR_NAME).generate().toString().replaceAll("\\s+", " ");
    }
}
