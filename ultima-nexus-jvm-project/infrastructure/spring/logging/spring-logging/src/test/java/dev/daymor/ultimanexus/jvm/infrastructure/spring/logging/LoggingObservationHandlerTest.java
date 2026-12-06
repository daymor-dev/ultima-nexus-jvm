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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.logging;

import java.util.List;
import java.util.stream.Stream;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.aop.ObservedAspect;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.NamingStrategy;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.dynamic.loading.ClassLoadingStrategy;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.slf4j.event.KeyValuePair;

import dev.daymor.ultimanexus.jvm.application.contract.logging.ObservationLoggingKeys;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link LoggingObservationHandler}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "PMD.MoreThanOneLogger", "PMD.ExceptionAsFlowControl"
})
class LoggingObservationHandlerTest {

    /** Tag key carrying the entity name on framework observations. */
    private static final String ENTITY_TAG = "entity";

    /** Tag key carrying the CRUD operation name on framework observations. */
    private static final String OPERATION_TAG = "operation";

    /** Tag key carrying the hexagonal layer name on framework observations. */
    private static final String LAYER_TAG = "layer";

    /** Sample entity tag value. */
    private static final String COMPANY = "company";

    /** Sample operation tag value. */
    private static final String SAVE = "save";

    /** Hexagonal-layer tag value used in fixtures. */
    private static final String SERVICE_LAYER = "service";

    /** Stub-target logger name asserted across the aspect-context tests. */
    private static final String TARGET_LOGGER_NAME = ObservedTarget.class.getName();

    /** Stub-bag observation name asserted across the non-aspect-context tests. */
    private static final String GENERIC_OBSERVATION_NAME = "server.requests";

    /** Stub fallback logger name asserted when the context exposes no target. */
    private static final String FALLBACK_LOGGER_NAME = LoggingObservationHandler.DEFAULT_LOGGER_NAME;

    /** Framework metric name shared by all stub observations. */
    private static final String METRIC_NAME = "ultima-nexus.crud";

    /** Sentinel string rendered when a captured key-value pair has a null value. */
    private static final String NULL_VALUE = "null";

    /** Mocked AspectJ join point reused across the aspect-context tests. */
    @Mock
    private ProceedingJoinPoint joinPoint;

    /** SUT — the handler under test. */
    private LoggingObservationHandler handler;

    /** Logback per-class logger for {@link ObservedTarget}. */
    private Logger targetLogger;

    /** Logback fallback logger. */
    private Logger fallbackLogger;

    /** Capturing appender attached to the per-class target logger. */
    private ListAppender<ILoggingEvent> targetAppender;

    /** Capturing appender attached to the fallback logger. */
    private ListAppender<ILoggingEvent> fallbackAppender;

    @BeforeEach
    void attachAppenders() {

        this.handler = new LoggingObservationHandler();
        final LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
        this.targetLogger = loggerContext.getLogger(TARGET_LOGGER_NAME);
        this.targetLogger.setLevel(Level.TRACE);
        this.targetAppender = new ListAppender<>();
        this.targetAppender.start();
        this.targetLogger.addAppender(this.targetAppender);

        this.fallbackLogger = loggerContext.getLogger(FALLBACK_LOGGER_NAME);
        this.fallbackLogger.setLevel(Level.TRACE);
        this.fallbackAppender = new ListAppender<>();
        this.fallbackAppender.start();
        this.fallbackLogger.addAppender(this.fallbackAppender);
    }

    @AfterEach
    void detachAppenders() {

        this.targetLogger.detachAppender(this.targetAppender);
        this.fallbackLogger.detachAppender(this.fallbackAppender);
    }

    @Test
    void shouldEmitEntryAndExitRecordsOnPerClassLoggerForAspectContext() {

        final ObservedAspect.ObservedAspectContext context = aspectContext();
        runFullObservation(context);

        assertThat(this.targetAppender.list).hasSize(2);
        final ILoggingEvent entry = this.targetAppender.list.get(0);
        assertThat(entry.getMessage()).isEqualTo(LoggingObservationHandler.ENTRY_MESSAGE);
        assertThat(entry.getLevel()).isEqualTo(Level.DEBUG);
        assertThat(keyValueNames(entry)).contains(LoggingObservationHandler.NAME_KEY, ENTITY_TAG, OPERATION_TAG,
            LAYER_TAG);

        final ILoggingEvent exit = this.targetAppender.list.get(1);
        assertThat(exit.getMessage()).isEqualTo(LoggingObservationHandler.EXIT_MESSAGE);
        assertThat(keyValueNames(exit)).contains(LoggingObservationHandler.DURATION_KEY);
    }

    @Test
    void shouldEmitErrorRecordWithCauseOnAspectContextWhenObservationFails() {

        final ObservedAspect.ObservedAspectContext context = aspectContext();
        final IllegalStateException failure = new IllegalStateException("boom");
        final ObservationRegistry registry = registryWithHandler();

        try {

            Observation.createNotStarted(METRIC_NAME, () -> context, registry).observe(() -> {

                throw failure;
            });
        } catch (final IllegalStateException ignored) {

            // intentional — assertion targets the captured records
        }

        assertThat(this.targetAppender.list)
            .anyMatch(event -> LoggingObservationHandler.ERROR_MESSAGE.equals(event.getMessage())
                && event.getThrowableProxy() != null);
    }

    @Test
    void shouldEmitOnFallbackLoggerWhenContextExposesNoTarget() {

        final Observation.Context context = new Observation.Context();
        context.setName(GENERIC_OBSERVATION_NAME);
        runFullObservation(context);

        assertThat(this.fallbackAppender.list).hasSize(2);
        final ILoggingEvent entry = this.fallbackAppender.list.get(0);
        assertThat(entry.getMessage()).isEqualTo(LoggingObservationHandler.ENTRY_MESSAGE);
        assertThat(keyValueNames(entry)).contains(LoggingObservationHandler.NAME_KEY);
    }

    @Test
    void shouldExposeAllLowCardinalityTagsOnEveryRecord() {

        final ObservedAspect.ObservedAspectContext context = aspectContext();
        runFullObservation(context);

        final ILoggingEvent entry = this.targetAppender.list.get(0);
        assertThat(keyValueValue(entry, ENTITY_TAG)).isEqualTo(COMPANY);
        assertThat(keyValueValue(entry, OPERATION_TAG)).isEqualTo(SAVE);
        assertThat(keyValueValue(entry, LAYER_TAG)).isEqualTo(SERVICE_LAYER);
    }

    @Test
    void shouldSupportAllObservationContexts() {

        assertThat(this.handler.supportsContext(new Observation.Context())).isTrue();
    }

    @Test
    void shouldFallBackToProxyClassLoggerWhenSuperclassIsObject() throws ReflectiveOperationException {

        // Arrange — Spring's CGLIB proxy classes carry "$$" in
        // their names (e.g. CompanyService$$EnhancerBySpringCGLIB$$abc).
        // userClassOf strips the proxy when the superclass is a real
        // user class. When the superclass IS Object (an unusual but
        // possible structure for a hand-rolled or third-party proxy),
        // userClassOf must keep the proxy class itself rather than
        // returning Object.class — emitting under Object's logger
        // would lose per-class routing for every such proxy.
        final Class<?> proxyClass = new ByteBuddy().with(new NamingStrategy.AbstractBase() {

            @Override
            protected String name(final TypeDescription superClass) {

                return "ProxyWithObjectSuper$$EnhancerByTest$$abc";
            }
        })
            .subclass(Object.class)
            .make()
            .load(Thread.currentThread().getContextClassLoader(), ClassLoadingStrategy.Default.WRAPPER)
            .getLoaded();

        final Observation.Context context = new Observation.Context();
        context.setName(GENERIC_OBSERVATION_NAME);
        context.put(ObservationLoggingKeys.TARGET_CLASS, proxyClass);
        final LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
        final Logger proxyLogger = loggerContext.getLogger(proxyClass.getName());
        proxyLogger.setLevel(Level.TRACE);
        final ListAppender<ILoggingEvent> proxyAppender = new ListAppender<>();
        proxyAppender.start();
        proxyLogger.addAppender(proxyAppender);

        runFullObservation(context);

        assertThat(proxyAppender.list).hasSize(2);
        assertThat(this.fallbackAppender.list).isEmpty();
        proxyLogger.detachAppender(proxyAppender);
    }

    private ObservedAspect.ObservedAspectContext aspectContext() {

        final ObservedAspect.ObservedAspectContext context = new ObservedAspect.ObservedAspectContext(this.joinPoint);
        context.put(ObservationLoggingKeys.TARGET_CLASS, ObservedTarget.class);
        return context;
    }

    private void runFullObservation(final Observation.Context context) {

        final ObservationRegistry registry = registryWithHandler();
        Observation.createNotStarted(new StubConvention(), () -> context, registry).observe(() -> {

            // intentional — assertion targets the captured records
        });
    }

    private ObservationRegistry registryWithHandler() {

        final ObservationRegistry registry = ObservationRegistry.create();
        registry.observationConfig().observationHandler(this.handler);
        return registry;
    }

    private static List<String> keyValueNames(final ILoggingEvent event) {

        final List<KeyValuePair> pairs = event.getKeyValuePairs();

        if (pairs == null) {

            return List.of();
        }
        return Stream.of(pairs.toArray(new KeyValuePair[0])).map(pair -> pair.key).toList();
    }

    private static String keyValueValue(final ILoggingEvent event, final String key) {

        final List<KeyValuePair> pairs = event.getKeyValuePairs();

        if (pairs == null) {

            return null;
        }
        return Stream.of(pairs.toArray(new KeyValuePair[0]))
            .filter(pair -> key.equals(pair.key))
            .map(LoggingObservationHandlerTest::renderValue)
            .findFirst()
            .orElse(null);
    }

    private static String renderValue(final KeyValuePair pair) {

        if (pair.value == null) {

            return NULL_VALUE;
        }
        return pair.value.toString();
    }

    /** Stub target whose concrete class drives the per-class logger name. */
    static final class ObservedTarget {

        Object save() {

            return null;
        }
    }

    /** Stub convention applying framework-standard tags to the test observation. */
    private static final class StubConvention implements ObservationConvention<Observation.Context> {

        @Override
        public boolean supportsContext(final Observation.Context context) {

            return true;
        }

        @Override
        public String getName() {

            return METRIC_NAME;
        }

        @Override
        public KeyValues getLowCardinalityKeyValues(final Observation.Context context) {

            return KeyValues.of(KeyValue.of(ENTITY_TAG, COMPANY), KeyValue.of(OPERATION_TAG, SAVE),
                KeyValue.of(LAYER_TAG, SERVICE_LAYER));
        }
    }
}
