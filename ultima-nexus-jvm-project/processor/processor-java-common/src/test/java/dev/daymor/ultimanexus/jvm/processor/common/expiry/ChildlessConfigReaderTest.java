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
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for what {@link ChildlessConfigReader} reads from a valid {@code @PurgeChildless} declaration.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildlessConfigReaderTest {

    /** The default batch size. */
    private static final int DEFAULT_BATCH = 1_000;

    /** The default batch count. */
    private static final int DEFAULT_BATCHES = 100;

    /** The child column pointing at the parent by default. */
    private static final String SESSION_ID = "session_id";

    /** The child table by default. */
    private static final String REFRESH_TOKEN = "refresh_token";

    /** The column a join column renames the key to. */
    private static final String FAMILY_ID = "family_id";

    /** A declared schedule name. */
    private static final String STALE = "stale-sessions";

    /** A table the entity configuration renames the child to. */
    private static final String TOKENS = "tokens";

    /** The property of the second child pointing at the parent. */
    private static final String OWNER = "owner";

    /** A declared grace in minutes. */
    private static final int GRACE_MINUTES = 30;

    /** The second child entity. */
    private static final String DEVICE_FQN = "com.example.Device";

    @Test
    void shouldReadTheParentTheChildTableAndTheDefaults() {

        final FakeSourceEnvironment environment
            = ChildlessFixtures.environmentWith(ChildlessFixtures.childEntity(ChildlessFixtures.pointingAtParent()));

        final ChildlessConfig config
            = ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()), environment)
                .orElseThrow();

        assertThat(environment.recorded().errors()).isEmpty();
        assertThat(config.name()).isEqualTo("sign-in-session-childless");
        assertThat(config.target()).isEqualTo(new ChildlessConfig.Target("sign_in_session", "id", "created_at",
            "INSTANT", List.of(new ChildlessConfig.Child(REFRESH_TOKEN, SESSION_ID))));
        assertThat(config.limits().retention()).isEqualTo(Duration.ofHours(1));
        assertThat(config.limits().batchSize()).isEqualTo(DEFAULT_BATCH);
        assertThat(config.limits().maxBatches()).isEqualTo(DEFAULT_BATCHES);
        assertThat(config.cadence()).isEqualTo(new ExpiryConfig.Cadence("0 0 * * * *", ""));
    }

    @Test
    void shouldReadTheDeclaredGraceAndName() {

        final FakeSourceEnvironment environment
            = ChildlessFixtures.environmentWith(ChildlessFixtures.childEntity(ChildlessFixtures.pointingAtParent()));

        final ChildlessConfig config = ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()
            .with(ChildlessFixtures.AFTER_ATTR, "PT" + GRACE_MINUTES + "M")
            .with("name", STALE)), environment).orElseThrow();

        assertThat(config.name()).isEqualTo(STALE);
        assertThat(config.limits().retention()).isEqualTo(Duration.ofMinutes(GRACE_MINUTES));
    }

    @Test
    void shouldTakeTheChildTableFromItsEntityConfigAndTheKeyFromItsJoinColumn() {

        final FakeSourceAnnotation entity
            = FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.EntityConfig").with("tableName", TOKENS);
        final FakeSourceProperty reference = ChildlessFixtures.pointingAtParent()
            .withAnnotation(FakeSourceAnnotation.of(ChildlessFixtures.RELATIONSHIP).with("joinColumn", FAMILY_ID));
        final FakeSourceEnvironment environment
            = ChildlessFixtures.environmentWith(ChildlessFixtures.childEntity(ChildlessFixtures.CHILD_FQN, reference,
                FakeSourceAnnotation.of(ChildlessFixtures.GENERATE_STACK).with("entity", entity)));

        final ChildlessConfig config
            = ChildlessFixtures.read(ChildlessFixtures.validParent(ChildlessFixtures.purge()), environment)
                .orElseThrow();

        assertThat(config.target().children()).containsExactly(new ChildlessConfig.Child(TOKENS, FAMILY_ID));
    }

    @Test
    void shouldReadEveryChildThatKeepsTheParentAlive() {

        final FakeSourceEnvironment environment
            = ChildlessFixtures.environmentWith(ChildlessFixtures.childEntity(ChildlessFixtures.pointingAtParent()),
                ChildlessFixtures.childEntity(DEVICE_FQN, FakeSourceProperty.of(OWNER, ChildlessFixtures.PARENT_FQN)));
        final FakeSourceAnnotation purge = ChildlessFixtures.purge()
            .with(ChildlessFixtures.CHILDREN_ATTR,
                List.of(ChildlessFixtures.child(ChildlessFixtures.CHILD_FQN, ChildlessFixtures.VIA),
                    ChildlessFixtures.child(DEVICE_FQN, OWNER)));

        final ChildlessConfig config
            = ChildlessFixtures.read(ChildlessFixtures.validParent(purge), environment).orElseThrow();

        assertThat(config.target().children()).containsExactly(new ChildlessConfig.Child(REFRESH_TOKEN, SESSION_ID),
            new ChildlessConfig.Child("device", "owner_id"));
    }

    @Test
    void shouldReadNothingWhenTheEntityDeclaresNoChildlessPurge() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(ChildlessFixtures.read(ExpiryFixtures.plainEntity(), environment)).isEmpty();
        assertThat(environment.recorded().errors()).isEmpty();
    }
}
