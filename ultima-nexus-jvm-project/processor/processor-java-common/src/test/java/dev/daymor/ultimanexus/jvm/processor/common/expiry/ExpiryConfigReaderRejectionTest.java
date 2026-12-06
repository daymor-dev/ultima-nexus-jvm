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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the declarations {@link ExpiryConfigReader} refuses: each one a purge that could never run, or
 * would scan its table, reported as a build error naming the fix.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExpiryConfigReaderRejectionTest {

    private static String onlyError(final FakeSourceEnvironment environment) {

        assertThat(environment.recorded().errors()).hasSize(1);
        return environment.recorded().errors().getFirst();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "field | missing      | does not declare", "after | 30 days      | ISO-8601 duration",
        "after | -PT1H        | negative", "cron  | * * *        | malformed cron", "zone  | Mars/Olympus | time zone",
        "name  | a.b c        | retune"
    })
    void shouldRejectInvalidAttribute(final String attribute, final String value, final String expected) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation declared = ExpiryFixtures.expires().with(attribute, value);

        assertThat(ExpiryFixtures.read(
            ExpiryFixtures.entityWith(declared,
                ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT)),
            ExpiryFixtures.relational(), environment)).isEmpty();
        assertThat(onlyError(environment)).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "batchSize,  0", "batchSize,  -1", "batchSize,  10001", "maxBatches, 0", "maxBatches, -1", "maxBatches, 10001"
    })
    void shouldRejectLimitsOutsideTheirBounds(final String attribute, final int value) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation declared = ExpiryFixtures.expires().with(attribute, value);

        assertThat(ExpiryFixtures.read(
            ExpiryFixtures.entityWith(declared,
                ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT)),
            ExpiryFixtures.relational(), environment)).isEmpty();
        assertThat(onlyError(environment)).contains(attribute).contains("outside 1 to 10000");
    }

    @Test
    void shouldRejectFieldWithoutIndex() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(ExpiryFixtures.read(
            ExpiryFixtures.entityWith(ExpiryFixtures.expires(),
                FakeSourceProperty.of(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT)),
            ExpiryFixtures.relational(), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("@Indexed").contains("scan the whole table");
    }

    @Test
    void shouldRejectFieldThatIsNotTemporal() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(ExpiryFixtures.read(
            ExpiryFixtures.entityWith(ExpiryFixtures.expires(),
                ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, "java.lang.String")),
            ExpiryFixtures.relational(), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("cannot say when a row expires");
    }

    @Test
    void shouldRejectEntityWithoutRelationalStore() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(ExpiryFixtures.read(
            ExpiryFixtures.entityWith(ExpiryFixtures.expires(),
                ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT)),
            ExpiryFixtures.nonRelational(), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("relational store");
    }

    @Test
    void shouldRejectCompositeKey() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType source = ExpiryFixtures
            .entityWith(ExpiryFixtures.expires(),
                ExpiryFixtures.indexedField(ExpiryFixtures.FIELD, ExpiryFixtures.INSTANT))
            .withAnnotation(FakeSourceAnnotation.of(ExpiryFixtures.COMPOSITE_KEY));

        assertThat(ExpiryFixtures.read(source, ExpiryFixtures.relational(), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("composite key");
    }
}
