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
import java.util.stream.Stream;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving the framework's
 * {@code LoggingObservationHandler} honours the per-entity
 * {@code @Logged} attribute set on the customized {@code Company}:
 * INFO-level records on the per-class {@code CompanyService} logger
 * carrying structured labels, argument rendering on entry records, and
 * per-operation filtering so {@code findAll} (not in the allow-list)
 * emits no record while {@code save} (in the list) does.
 *
 * <p>
 * These assertions are white-box: they attach a Logback
 * {@code ListAppender} to the generated per-class service logger and
 * inspect the structured {@code KeyValuePair}s of each record — a
 * surface below the HTTP boundary that the generated functional-test
 * harness cannot reach. The universal, black-box part of the logging
 * surface (the {@code X-Request-ID} correlation header echoed by
 * {@code MdcCorrelationIdFilter}) is covered by the generated
 * {@code FTCorrelationIdTest} mixed into {@code CompanyFT}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class CompanyLoggingFT {

    /** Generated service-class FQN used as the per-class SLF4J logger name. */
    private static final String COMPANY_SERVICE_LOGGER
        = "dev.daymor.ultimanexus.jvm.example.spring.crud.customized.CompanyService";

    /** Framework entry message constant. */
    private static final String ENTRY_MESSAGE = "framework.entry";

    /** Framework exit message constant. */
    private static final String EXIT_MESSAGE = "framework.exit";

    /** Structured-field key carrying the operation label. */
    private static final String OPERATION_KEY = "operation";

    /** Structured-field key carrying the entity label. */
    private static final String ENTITY_KEY = "entity";

    /** Structured-field key carrying the duration. */
    private static final String DURATION_KEY = "duration_ms";

    /** Structured-field key carrying rendered arguments. */
    private static final String ARGUMENTS_KEY = "arguments";

    /** Operation in the {@code @Logged(operations=...)} allow-list. */
    private static final String SAVE_OPERATION = "save";

    /** Operation NOT in the {@code @Logged(operations=...)} allow-list. */
    private static final String FIND_ALL_OPERATION = "findAll";

    /** Entity label value. */
    private static final String COMPANY = "company";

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
    void shouldEmitInfoLevelEntryAndExitWithArgumentsForAllowedOperation() {

        client.post()
            .uri(COMPANIES_PATH)
            .body(Map.of(NAME_KEY, "Logged Co", STATUS_KEY, ACTIVE_STATUS))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.CREATED);

        final List<ILoggingEvent> saveEvents
            = appender.list.stream().filter(event -> SAVE_OPERATION.equals(keyValue(event, OPERATION_KEY))).toList();
        assertThat(saveEvents).as("Expected at least one entry + one exit record for the save operation")
            .hasSizeGreaterThanOrEqualTo(2);

        final ILoggingEvent entry = saveEvents.stream()
            .filter(event -> ENTRY_MESSAGE.equals(event.getMessage()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No framework.entry record for save"));
        assertThat(entry.getLevel()).as("Annotation level=INFO must drive the record level").isEqualTo(Level.INFO);
        assertThat(keyValue(entry, ENTITY_KEY)).isEqualTo(COMPANY);
        assertThat(keyValue(entry, ARGUMENTS_KEY))
            .as("Annotation arguments=true must surface the rendered argument list")
            .isNotNull();

        final ILoggingEvent exit = saveEvents.stream()
            .filter(event -> EXIT_MESSAGE.equals(event.getMessage()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No framework.exit record for save"));
        assertThat(exit.getLevel()).isEqualTo(Level.INFO);
        assertThat(keyValue(exit, DURATION_KEY)).as("Exit records must carry the duration_ms field").isNotNull();
    }

    @Test
    void shouldSuppressRecordsForOperationOutsideTheAllowList() {

        client.get().uri(COMPANIES_PATH).exchange().expectStatus().isEqualTo(HttpStatus.OK);

        final boolean anyFindAllRecord
            = appender.list.stream().anyMatch(event -> FIND_ALL_OPERATION.equals(keyValue(event, OPERATION_KEY)));
        assertThat(anyFindAllRecord)
            .as("Annotation operations={SAVE,DELETE_BY_ID} must suppress findAll entry/exit records")
            .isFalse();
    }

    private static String keyValue(final ILoggingEvent event, final String key) {

        final List<KeyValuePair> pairs = event.getKeyValuePairs();

        if (pairs == null) {

            return null;
        }
        return Stream.of(pairs.toArray(new KeyValuePair[0]))
            .filter(pair -> key.equals(pair.key))
            .map(CompanyLoggingFT::renderValue)
            .findFirst()
            .orElse(null);
    }

    private static String renderValue(final KeyValuePair pair) {

        if (pair.value == null) {

            return "null";
        }
        return pair.value.toString();
    }
}
