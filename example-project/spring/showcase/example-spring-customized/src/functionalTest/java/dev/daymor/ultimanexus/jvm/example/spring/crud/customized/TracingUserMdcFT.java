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

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.RoleSwitchingTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving the framework's {@code MdcUserContextFilter}
 * binds the authenticated principal onto MDC as the ECS
 * {@code user.name} field for the duration of a request, so every log
 * record emitted while a user is acting carries their identity.
 *
 * <p>
 * The assertion is white-box: it attaches a Logback
 * {@code ListAppender} to the generated per-class {@code CompanyService}
 * logger and inspects the {@code MDCPropertyMap} of each record — a
 * surface below the HTTP boundary the generated black-box harness
 * cannot reach, since MDC fields appear in the structured log output,
 * not in response headers. The complementary black-box correlation
 * surface (the echoed {@code X-Request-ID}) is covered by the generated
 * {@code FTCorrelationIdTest} on {@code CompanyFT}.
 * </p>
 *
 * <p>
 * Distributed-trace identifiers ({@code traceId} / {@code spanId}) are
 * supplied by Micrometer Tracing and Spring Boot, not the framework, so
 * they are not asserted here; the framework's contribution is the
 * {@code user.name} field, which the platform does not add on its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, RoleSwitchingTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class TracingUserMdcFT {

    /** Generated service-class FQN used as the per-class SLF4J logger name. */
    private static final String COMPANY_SERVICE_LOGGER
        = "dev.daymor.ultimanexus.jvm.example.spring.crud.customized.CompanyService";

    /** Principal name returned by the role-switching test accessor. */
    private static final String TEST_PRINCIPAL = "test-principal";

    /** Companies collection endpoint path. */
    private static final String COMPANIES_PATH = "/api/companies";

    /** Request body key for the company name. */
    private static final String NAME_KEY = "name";

    /** Request body key for the company status. */
    private static final String STATUS_KEY = "status";

    /** Active status value. */
    private static final String ACTIVE_STATUS = "ACTIVE";

    /** REST test client. */
    @Autowired
    private RestTestClient client;

    /** Capturing appender attached to the per-class service logger for each test. */
    private ListAppender<ILoggingEvent> appender;

    /** The Logback logger the handler writes generated-service records to. */
    private Logger logbackLogger;

    @BeforeEach
    void attachAppender() {

        final LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
        logbackLogger = loggerContext.getLogger(COMPANY_SERVICE_LOGGER);
        logbackLogger.setLevel(Level.TRACE);
        appender = new ListAppender<>();
        appender.start();
        logbackLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {

        logbackLogger.detachAppender(appender);
    }

    @Test
    void shouldBindAuthenticatedUserOntoMdcForTheRequest() {

        client.post()
            .uri(COMPANIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME_KEY, "Traced Co", STATUS_KEY, ACTIVE_STATUS))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.CREATED);

        final List<ILoggingEvent> records = appender.list;
        assertThat(records).as("Expected at least one service log record carrying MDC").isNotEmpty();
        assertThat(records)
            .as("Every record emitted during the authenticated request must carry the user.name MDC field")
            .allSatisfy(
                record -> assertThat(record.getMDCPropertyMap()).containsEntry(CorrelationKeys.USER, TEST_PRINCIPAL));
    }
}
