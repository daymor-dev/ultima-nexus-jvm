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
import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link ExpiryConfigReader} reads the rows an {@code @Expires} declaration marks spent before
 * they expire, and which spent declarations it refuses.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExpiryConfigReaderSpentTest {

    /** The attribute naming the spent component. */
    private static final String SPENT = "spent";

    /** The attribute holding the spent retention. */
    private static final String SPENT_AFTER = "spentAfter";

    /** The flag component of the fixtures. */
    private static final String REVOKED = "revoked";

    /** The moment component of the fixtures. */
    private static final String CONSUMED_AT = "consumedAt";

    /** The role of the spent component in the diagnostics. */
    private static final String SPENT_FIELD = "spent field";

    /** A component that is neither boolean nor temporal. */
    private static final String STATUS = "status";

    /** One hour as a duration. */
    private static final String ONE_HOUR = "PT1H";

    /** Minutes of spent retention. */
    private static final int TEN = 10;

    /** The type of a primitive flag. */
    private static final String BOOLEAN = "boolean";

    private static FakeSourceProperty expiry() {

        return ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT);
    }

    private static Optional<ExpiryConfig> read(
        final FakeSourceAnnotation declared, final FakeSourceEnvironment environment,
        final FakeSourceProperty... fields) {

        final FakeSourceProperty[] all = new FakeSourceProperty[fields.length + 1];

        all[0] = expiry();
        System.arraycopy(fields, 0, all, 1, fields.length);
        return ExpiryFixtures.read(ExpiryFixtures.entityWith(declared, all), ExpiryFixtures.relational(), environment);
    }

    private static String onlyError(final FakeSourceEnvironment environment) {

        assertThat(environment.recorded().errors()).hasSize(1);
        return environment.recorded().errors().getFirst();
    }

    @Test
    void shouldDeclareNoSpentRuleByDefault() {

        final ExpiryConfig config = read(ExpiryFixtures.expires(), new FakeSourceEnvironment()).orElseThrow();

        assertThat(config.target().spent()).isNull();
        assertThat(config.limits().spentRetention()).isEqualTo(Duration.ZERO);
    }

    @Test
    void shouldReadBooleanSpentComponentsAsFlagColumns() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final ExpiryConfig config = read(ExpiryFixtures.expires().with(SPENT, REVOKED), environment,
            ExpiryFixtures.indexedField(REVOKED, BOOLEAN)).orElseThrow();

        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(config.target().spent()).isEqualTo(new ExpiryConfig.Spent(REVOKED, ""));
        assertThat(config.target().spent().isFlag()).isTrue();
    }

    @Test
    void shouldAcceptBoxedBooleansAsFlags() {

        final ExpiryConfig config = read(ExpiryFixtures.expires().with(SPENT, REVOKED), new FakeSourceEnvironment(),
            ExpiryFixtures.indexedField(REVOKED, "java.lang.Boolean")).orElseThrow();

        assertThat(config.target().spent().isFlag()).isTrue();
    }

    @Test
    void shouldReadTemporalSpentComponentsWithTheirRetention() {

        final ExpiryConfig config
            = read(ExpiryFixtures.expires().with(SPENT, CONSUMED_AT).with(SPENT_AFTER, "PT" + TEN + "M"),
                new FakeSourceEnvironment(), ExpiryFixtures.indexedField(CONSUMED_AT, ExpiryFixtures.INSTANT))
                .orElseThrow();

        assertThat(config.target().spent()).isEqualTo(new ExpiryConfig.Spent("consumed_at", "INSTANT"));
        assertThat(config.limits().spentRetention()).isEqualTo(Duration.ofMinutes(TEN));
    }

    @Test
    void shouldRejectSpentComponentsTheRecordDoesNotDeclare() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(read(ExpiryFixtures.expires().with(SPENT, "missing"), environment)).isEmpty();
        assertThat(onlyError(environment)).contains(SPENT_FIELD).contains("does not declare");
    }

    @Test
    void shouldRejectSpentComponentsThatAreNeitherBooleanNorTemporal() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(read(ExpiryFixtures.expires().with(SPENT, STATUS), environment,
            ExpiryFixtures.indexedField(STATUS, "java.lang.String"))).isEmpty();
        assertThat(onlyError(environment)).contains("cannot mark a row spent");
    }

    @Test
    void shouldRejectSpentComponentsWithoutIndex() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(
            read(ExpiryFixtures.expires().with(SPENT, REVOKED), environment, FakeSourceProperty.of(REVOKED, BOOLEAN)))
            .isEmpty();
        assertThat(onlyError(environment)).contains(SPENT_FIELD).contains("@Indexed");
    }

    @Test
    void shouldRejectSpentRetentionsOnFlagsBecauseTheyHaveNoMomentToCountFrom() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(read(ExpiryFixtures.expires().with(SPENT, REVOKED).with(SPENT_AFTER, ONE_HOUR), environment,
            ExpiryFixtures.indexedField(REVOKED, BOOLEAN))).isEmpty();
        assertThat(onlyError(environment)).contains("no moment to count it from");
    }

    @Test
    void shouldRejectSpentRetentionsWithoutSpentComponents() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(read(ExpiryFixtures.expires().with(SPENT_AFTER, ONE_HOUR), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("without naming the spent component");
    }

    @Test
    void shouldRejectMalformedOrNegativeSpentRetentions() {

        final FakeSourceEnvironment malformed = new FakeSourceEnvironment();
        final FakeSourceEnvironment negative = new FakeSourceEnvironment();
        final FakeSourceProperty consumed = ExpiryFixtures.indexedField(CONSUMED_AT, ExpiryFixtures.INSTANT);

        assertThat(
            read(ExpiryFixtures.expires().with(SPENT, CONSUMED_AT).with(SPENT_AFTER, "soon"), malformed, consumed))
            .isEmpty();
        assertThat(
            read(ExpiryFixtures.expires().with(SPENT, CONSUMED_AT).with(SPENT_AFTER, "-PT1H"), negative, consumed))
            .isEmpty();
        assertThat(onlyError(malformed)).contains("spent retention").contains("ISO-8601");
        assertThat(onlyError(negative)).contains("negative");
    }
}
