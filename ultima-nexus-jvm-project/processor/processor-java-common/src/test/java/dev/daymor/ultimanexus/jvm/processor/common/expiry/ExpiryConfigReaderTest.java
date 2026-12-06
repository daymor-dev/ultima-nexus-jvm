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

package dev.daymor.ultimanexus.jvm.processor.common.expiry;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for what {@link ExpiryConfigReader} reads from a valid {@code @Expires} declaration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExpiryConfigReaderTest {

    /** The default batch size. */
    private static final int DEFAULT_BATCH = 1_000;

    /** The default batch count. */
    private static final int DEFAULT_BATCHES = 100;

    /** A declared batch size. */
    private static final int DECLARED_BATCH = 250;

    /** A declared batch count. */
    private static final int DECLARED_BATCHES = 4;

    /** A declared retention in days. */
    private static final int DECLARED_DAYS = 30;

    /** A declared cron expression. */
    private static final String DECLARED_CRON = "0 30 3 * * *";

    /** A declared zone. */
    private static final String DECLARED_ZONE = "Europe/Paris";

    /** A column name the migration quotes. */
    private static final String RESERVED = "start";

    /** A declared schedule name. */
    private static final String DECLARED_NAME = "attempts-purge";

    @Test
    void shouldReadDefaultsWhenOnlyTheFieldIsNamed() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final ExpiryConfig config
            = ExpiryFixtures
                .read(
                    ExpiryFixtures.entityWith(ExpiryFixtures.expires(),
                        ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT)),
                    ExpiryFixtures.relational(), environment)
                .orElseThrow();

        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(config.name()).isEqualTo("login-attempt-expiry");
        assertThat(config.target())
            .isEqualTo(new ExpiryConfig.Target(ExpiryFixtures.TABLE, "id", "attempted_at", "INSTANT"));
        assertThat(config.limits()).isEqualTo(new ExpiryConfig.Limits(Duration.ZERO, DEFAULT_BATCH, DEFAULT_BATCHES));
        assertThat(config.cadence()).isEqualTo(new ExpiryConfig.Cadence("0 0 * * * *", ""));
    }

    @Test
    void shouldReadDeclaredRetentionNameLimitsAndCadence() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation declared = ExpiryFixtures.expires()
            .with(ExpiryFixtures.AFTER_ATTR, "P30D")
            .with(ExpiryFixtures.NAME_ATTR, DECLARED_NAME)
            .with(ExpiryFixtures.BATCH_ATTR, DECLARED_BATCH)
            .with(ExpiryFixtures.BATCHES_ATTR, DECLARED_BATCHES)
            .with(ExpiryFixtures.CRON_ATTR, DECLARED_CRON)
            .with(ExpiryFixtures.ZONE_ATTR, DECLARED_ZONE);

        final ExpiryConfig config
            = ExpiryFixtures
                .read(
                    ExpiryFixtures.entityWith(declared,
                        ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT)),
                    ExpiryFixtures.relational(), environment)
                .orElseThrow();

        assertThat(config.name()).isEqualTo(DECLARED_NAME);
        assertThat(config.limits())
            .isEqualTo(new ExpiryConfig.Limits(Duration.ofDays(DECLARED_DAYS), DECLARED_BATCH, DECLARED_BATCHES));
        assertThat(config.cadence()).isEqualTo(new ExpiryConfig.Cadence(DECLARED_CRON, DECLARED_ZONE));
    }

    @ParameterizedTest
    @CsvSource({
        "java.time.Instant,        INSTANT", "java.time.OffsetDateTime, OFFSET_DATE_TIME",
        "java.time.LocalDateTime,  LOCAL_DATE_TIME", "java.time.LocalDate,      LOCAL_DATE"
    })
    void shouldMapEachTemporalTypeToItsColumnConstant(final String type, final String constant) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final ExpiryConfig config
            = ExpiryFixtures
                .read(
                    ExpiryFixtures.entityWith(ExpiryFixtures.expires(),
                        ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, type)),
                    ExpiryFixtures.relational(), environment)
                .orElseThrow();

        assertThat(config.target().columnType()).isEqualTo(constant);
    }

    @Test
    void shouldReadNothingWhenTheEntityDeclaresNoPurge() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(ExpiryFixtures.read(ExpiryFixtures.plainEntity(), ExpiryFixtures.relational(), environment))
            .isEmpty();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldQuoteReservedColumnNamesAsTheMigrationDoes() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final ExpiryConfig config
            = ExpiryFixtures
                .read(
                    ExpiryFixtures.entityWith(ExpiryFixtures.expires().with(ExpiryFixtures.FIELD_ATTR, RESERVED),
                        ExpiryFixtures.indexedField(RESERVED, ExpiryFixtures.INSTANT)),
                    ExpiryFixtures.relational(), environment)
                .orElseThrow();

        assertThat(config.target().expiryColumn()).isEqualTo("\"start\"");
    }
}
