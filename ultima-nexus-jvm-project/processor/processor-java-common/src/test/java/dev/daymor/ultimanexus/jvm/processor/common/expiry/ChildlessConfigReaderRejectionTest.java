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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the declarations {@link ChildlessConfigReader} refuses: each one a purge that could never run or
 * could take a parent that is still needed, reported as a build error naming the fix.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildlessConfigReaderRejectionTest {

    /** The type of a component that points at nothing and is not temporal. */
    private static final String STRING = "java.lang.String";

    private static FakeSourceEnvironment withChild() {

        return ChildlessFixtures.environmentWith(ChildlessFixtures.childEntity(ChildlessFixtures.pointingAtParent()));
    }

    private static String onlyError(final FakeSourceEnvironment environment) {

        assertThat(environment.recorded().errors()).hasSize(1);
        return environment.recorded().errors().getFirst();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "field | missing      | does not declare", "after | 30 days      | ISO-8601 duration",
        "after | -PT1H        | negative", "after | PT0S         | zero grace", "cron  | * * *        | malformed cron",
        "zone  | Mars/Olympus | time zone", "name  | a.b c        | retune"
    })
    void shouldRejectInvalidAttribute(final String attribute, final String value, final String expected) {

        final FakeSourceEnvironment environment = withChild();

        assertThat(ChildlessFixtures
            .read(ChildlessFixtures.validParent(ChildlessFixtures.purge().with(attribute, value)), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "batchSize,  0", "batchSize,  10001", "maxBatches, 0", "maxBatches, 10001"
    })
    void shouldRejectLimitsOutsideTheirBounds(final String attribute, final int value) {

        final FakeSourceEnvironment environment = withChild();

        assertThat(ChildlessFixtures
            .read(ChildlessFixtures.validParent(ChildlessFixtures.purge().with(attribute, value)), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains(attribute).contains("outside 1 to 10000");
    }

    @Test
    void shouldRejectParentWithoutCreationIndex() {

        final FakeSourceEnvironment environment = withChild();

        assertThat(ChildlessFixtures.read(ChildlessFixtures.parent(ChildlessFixtures.purge(),
            FakeSourceProperty.of(ChildlessFixtures.CREATED, ExpiryFixtures.INSTANT)), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("@Indexed");
    }

    @Test
    void shouldRejectCreationFieldThatIsNotTemporal() {

        final FakeSourceEnvironment environment = withChild();

        assertThat(ChildlessFixtures.read(ChildlessFixtures.parent(ChildlessFixtures.purge(),
            ExpiryFixtures.indexedField(ChildlessFixtures.CREATED, STRING)), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("cannot say when a row expires");
    }

    @Test
    void shouldRejectDeclarationWithoutChildrenBecauseEveryParentWouldGoAtOnce() {

        final FakeSourceEnvironment environment = withChild();
        final FakeSourceAnnotation purge = ChildlessFixtures.purge().with(ChildlessFixtures.CHILDREN_ATTR, List.of());

        assertThat(ChildlessFixtures.read(ChildlessFixtures.validParent(purge), environment)).isEmpty();
        assertThat(onlyError(environment)).contains("names no children");
    }

    @Test
    void shouldRejectChildThatCannotBeFound() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains("cannot be read");
    }

    @Test
    void shouldRejectChildrenThatAreNotGeneratedEntities() {

        final FakeSourceEnvironment environment
            = ChildlessFixtures.environmentWith(FakeSourceType.withProperties(ChildlessFixtures.CHILD_FQN,
                SourceShape.RECORD, List.of(ChildlessFixtures.pointingAtParent()), List.of()));

        assertThat(ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains("not a @GenerateStack entity");
    }

    @Test
    void shouldRejectChildPropertyItDoesNotDeclare() {

        final FakeSourceEnvironment environment = ChildlessFixtures.environmentWith(
            ChildlessFixtures.childEntity(FakeSourceProperty.of("other", ChildlessFixtures.PARENT_FQN)));

        assertThat(ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains("which it does not declare");
    }

    @Test
    void shouldRejectChildPropertyThatDoesNotPointAtTheParent() {

        final FakeSourceEnvironment environment = ChildlessFixtures
            .environmentWith(ChildlessFixtures.childEntity(FakeSourceProperty.of(ChildlessFixtures.VIA, STRING)));

        assertThat(ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains("name the property that points at the parent");
    }

    @Test
    void shouldRejectEntityWithoutRelationalStore() {

        final FakeSourceEnvironment environment = withChild();

        assertThat(ChildlessConfigReader.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()),
            ChildlessFixtures.PARENT_NAME, ChildlessFixtures.PARENT_TABLE, ExpiryFixtures.nonRelational(), environment))
            .isEmpty();
        assertThat(onlyError(environment)).contains("relational store");
    }

    @Test
    void shouldRejectCompositeKey() {

        final FakeSourceEnvironment environment = withChild();
        final FakeSourceType parent = ChildlessFixtures.validParent(ChildlessFixtures.purge())
            .withAnnotation(FakeSourceAnnotation.of(ExpiryFixtures.COMPOSITE_KEY));

        assertThat(ChildlessFixtures.read(parent, environment)).isEmpty();
        assertThat(onlyError(environment)).contains("composite key");
    }
}
