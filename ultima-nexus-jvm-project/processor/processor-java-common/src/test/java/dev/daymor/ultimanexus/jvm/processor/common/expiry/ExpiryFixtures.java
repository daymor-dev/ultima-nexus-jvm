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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * Builders shared by the {@code @Expires} reading tests: an entity, its annotation and the plan it persists with.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ExpiryFixtures {

    /** The entity of the fixtures. */
    static final String ENTITY = "LoginAttempt";

    /** The table of the fixtures. */
    static final String TABLE = "login_attempt";

    /** The expiry field of the fixtures. */
    static final String FIELD = "attemptedAt";

    /** The {@code Instant} type name. */
    static final String INSTANT = "java.time.Instant";

    /** The attribute naming the field. */
    static final String FIELD_ATTR = "field";

    /** The attribute carrying the schedule name. */
    static final String NAME_ATTR = "name";

    /** The attribute carrying the batch size. */
    static final String BATCH_ATTR = "batchSize";

    /** The attribute carrying the batch count. */
    static final String BATCHES_ATTR = "maxBatches";

    /** The attribute carrying the retention. */
    static final String AFTER_ATTR = "after";

    /** The attribute carrying the cron expression. */
    static final String CRON_ATTR = "cron";

    /** The attribute carrying the zone. */
    static final String ZONE_ATTR = "zone";

    /** The {@code @CompositeKey} annotation name. */
    static final String COMPOSITE_KEY = "dev.daymor.ultimanexus.jvm.annotation.CompositeKey";

    /** The {@code @Indexed} annotation name. */
    private static final String INDEXED_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.Indexed";

    /** The package of the fixture entity. */
    private static final String PACKAGE = "com.example.";

    private ExpiryFixtures() {

        // Not instantiable
    }

    static FakeSourceProperty indexedField(final String name, final String type) {

        return FakeSourceProperty.of(name, type).withAnnotation(FakeSourceAnnotation.of(INDEXED_ANNOTATION));
    }

    static FakeSourceAnnotation expires() {

        return FakeSourceAnnotation.of(ExpiryConfigReader.EXPIRES_FQN).with(FIELD_ATTR, FIELD);
    }

    static FakeSourceType entityWith(final FakeSourceAnnotation expires, final FakeSourceProperty... fields) {

        final List<FakeSourceProperty> properties = new ArrayList<>();

        properties.add(FakeSourceProperty.of("id", "java.util.UUID"));
        properties.addAll(List.of(fields));
        return FakeSourceType.withProperties(PACKAGE + ENTITY, SourceShape.RECORD, properties, List.of())
            .withAnnotation(expires);
    }

    static FakeSourceType plainEntity() {

        return FakeSourceType.of(PACKAGE + ENTITY, SourceShape.RECORD, List.of("id"), List.of());
    }

    static AdapterPlan relational() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));
    }

    static AdapterPlan nonRelational() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.noneOf(OutputAdapterKind.class));
    }

    static Optional<ExpiryConfig> read(
        final FakeSourceType source, final AdapterPlan plan, final FakeSourceEnvironment environment) {

        return ExpiryConfigReader.read(source, ENTITY, TABLE, plan, environment);
    }
}
