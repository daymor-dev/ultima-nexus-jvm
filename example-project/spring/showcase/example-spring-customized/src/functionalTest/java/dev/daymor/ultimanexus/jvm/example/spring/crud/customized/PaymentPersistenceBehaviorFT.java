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

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional coverage of the open {@code PersistenceBehavior} extension point on
 * the {@link Payment} surface: a hand-written {@link PortAuditPersistenceBehavior}
 * {@code @Component} joins every generated port's behavior chain and observes a
 * real write.
 *
 * <p>
 * {@code Payment} carries {@code @PersistencePolicy(retry = "resilient",
 * portMetrics = true)}, so its generated {@code PaymentPersistenceAdapter} is
 * wrapped by the framework's retry and metrics behaviors. The application also
 * declares {@code PortAuditPersistenceBehavior} — a custom behavior the framework
 * folds into the same chain with no change to generated code. This test asserts
 * (1) the generated service receives a proxy of the composed
 * {@code PaymentOutputPort} interface rather than the bare adapter, proving the
 * interface-based wrapping, and (2) a {@code POST /payments} increments the custom
 * behavior's write tally for {@code paymentPersistenceAdapter}, proving the custom
 * behavior actually wraps the store write end-to-end.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PortAuditPersistenceBehavior
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class PaymentPersistenceBehaviorFT {

    /** HTTP base path for the generated Payment controller. */
    private static final String PAYMENTS_PATH = "/api/payments";

    /** The wrapped Payment persistence-adapter bean name. */
    private static final String PAYMENT_PORT_BEAN = "paymentPersistenceAdapter";

    /** Request body posting a single payment by its reference. */
    private static final String PAYMENT_BODY = "{\"reference\":\"PAY-behavior-1\"}";

    /** The custom behavior whose tally proves it wrapped the store write. */
    @Autowired
    private PortAuditPersistenceBehavior audit;

    /** The context, used to assert the port bean is an AOP proxy of the interface. */
    @Autowired
    private ApplicationContext context;

    /** The REST client driving the generated controller. */
    @Autowired
    private RestTestClient restClient;

    @Test
    void shouldWrapPaymentPortWithCustomBehaviorWhenPersisting() {

        // Arrange
        final long before = audit.writeCount(PAYMENT_PORT_BEAN);
        final Object portBean = context.getBean(PAYMENT_PORT_BEAN);

        // Act
        restClient.post()
            .uri(PAYMENTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(PAYMENT_BODY)
            .exchange()
            .expectStatus()
            .isCreated();

        // Assert — the injected port is an interface proxy, and the custom
        // behavior counted exactly this write.
        assertThat(AopUtils.isAopProxy(portBean)).as("port bean is an AOP proxy").isTrue();
        assertThat(portBean).as("proxy exposes the composed port interface").isInstanceOf(PaymentOutputPort.class);
        assertThat(audit.writeCount(PAYMENT_PORT_BEAN)).as("custom behavior tallied the write").isEqualTo(before + 1);
    }
}
