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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendActionAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendTransitionAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAction;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.OrderDto;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.persistence.client.OrderClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.persistence.frontend.OrderFrontendActionAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.persistence.frontend.OrderFrontendTransitionAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end functional test proving the generated lifecycle-transition seam the
 * Vaadin list view's transition buttons drive.
 *
 * <p>
 * The Vaadin transition column renders one button per event legal from a row's
 * current state and fires it through the generated
 * {@code OrderFrontendTransitionAccessor}, which delegates to the typed
 * {@code OrderClient} over HTTP. This test exercises that exact seam against a
 * running backend: a {@code DRAFT} order is seeded through the in-process service,
 * then the transition accessor — built over a {@code ClientTransport} pointed at
 * the live application exactly as the framework wires it for
 * {@code dataAccess = CLIENT} — is asserted to list the events legal from
 * {@code DRAFT}, fire {@code submit} (advancing the state, verified by reading the
 * row back through the client), and have its structurally-legal-but-guarded
 * {@code ship} refused with a {@code 409} because the order is unpaid, proving the
 * guard stays server-enforced.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class OrderFrontendFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "order";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** A sample order reference. */
    private static final String REFERENCE = "ORD-FT-1";

    /** The lifecycle event advancing a draft order. */
    private static final String SUBMIT = "submit";

    /** The guarded lifecycle event refused while the order is unpaid. */
    private static final String SHIP = "ship";

    /** The no-argument business action surfaced as a row button. */
    private static final String MARK_PAID = "markPaid";

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The client-bound transition accessor bean generated for the multi-repo binding. */
    @Autowired
    private OrderFrontendTransitionAccessor wiredAccessor;

    /** The client-bound action accessor bean generated for the multi-repo binding. */
    @Autowired
    private OrderFrontendActionAccessor wiredActionAccessor;

    @Test
    void shouldDriveTheLifecycleThroughTheGeneratedTransitionSeamOverTheClient() {

        final ClientTransport transport = transport();
        final UUID id
            = new OrderClient(transport).save(new OrderDto(null, REFERENCE, OrderStatus.DRAFT, false)).getId();
        final FrontendTransitionAccessor<UUID> accessor = new OrderFrontendTransitionAccessor(transport);

        final List<String> fromDraft = accessor.availableTransitions(id);

        assertThat(fromDraft).as("the events legal from DRAFT are offered as buttons").contains(SUBMIT);

        accessor.fire(id, SUBMIT);

        assertThat(new OrderClient(transport).findById(id).status())
            .as("firing submit advances the order to SUBMITTED over the client")
            .isEqualTo(OrderStatus.SUBMITTED);
    }

    @Test
    void shouldRefuseGuardedTransitionServerSide() {

        final ClientTransport transport = transport();
        final OrderClient client = new OrderClient(transport);
        final UUID id = client.save(new OrderDto(null, REFERENCE, OrderStatus.DRAFT, false)).getId();
        client.submit(id);
        final FrontendTransitionAccessor<UUID> accessor = new OrderFrontendTransitionAccessor(transport);

        assertThatThrownBy(() -> accessor.fire(id, SHIP))
            .as("shipping an unpaid order is refused by the server-side guard")
            .isInstanceOf(ClientException.class);
        assertThat(wiredAccessor).as("the client-bound transition accessor bean is wired into the context").isNotNull();
    }

    @Test
    void shouldInvokeBusinessActionThroughGeneratedActionSeamOverClient() {

        final ClientTransport transport = transport();
        final OrderClient client = new OrderClient(transport);
        final UUID id = client.save(new OrderDto(null, REFERENCE, OrderStatus.DRAFT, false)).getId();
        final FrontendActionAccessor<UUID> accessor = new OrderFrontendActionAccessor(transport);

        assertThat(accessor.availableActions())
            .as("the no-arg business action is offered as a button, distinct from the transitions")
            .extracting(UiAction::operationId)
            .containsExactly(MARK_PAID);
        assertThat(accessor.availableActions())
            .as("the control carries the wording and confirmation the entity declared")
            .allSatisfy(action -> {

                assertThat(action.label()).isEqualTo("Mark as paid");
                assertThat(action.confirm()).isTrue();
            });

        accessor.invoke(id, MARK_PAID);

        assertThat(client.findById(id).paid()).as("invoking mark-paid marks the order paid over the client").isTrue();
        assertThat(wiredActionAccessor).as("the client-bound action accessor bean is wired into the context")
            .isNotNull();
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}
