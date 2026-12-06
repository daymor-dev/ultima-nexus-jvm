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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RateLimitAccessMethods}: a rejecting limit gets the {@code 429} suite, a throttling one the
 * suite asserting its callers are held and served, and never both — a throttled endpoint never answers the
 * {@code 429} the first suite waits for.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The exceed action that refuses an exhausted caller. */
    private static final String REJECT = "REJECT";

    /** The exceed action that holds an exhausted caller. */
    private static final String THROTTLE = "THROTTLE";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Note";

    @Test
    void shouldChooseRejectingSuiteForRejectingLimit() {

        final EntityMetadata metadata = metadata(REJECT);

        assertThat(RateLimitAccessMethods.rejects(metadata, flags(true))).isTrue();
        assertThat(RateLimitAccessMethods.throttles(metadata, flags(true))).isFalse();
    }

    @Test
    void shouldChooseThrottlingSuiteForThrottlingLimit() {

        final EntityMetadata metadata = metadata(THROTTLE);

        assertThat(RateLimitAccessMethods.throttles(metadata, flags(true))).isTrue();
        assertThat(RateLimitAccessMethods.rejects(metadata, flags(true))).isFalse();
    }

    @Test
    void shouldChooseNoSuiteWithoutFindAll() {

        final EntityMetadata metadata = metadata(THROTTLE);

        assertThat(RateLimitAccessMethods.throttles(metadata, flags(false))).isFalse();
        assertThat(RateLimitAccessMethods.rejects(metadata, flags(false))).isFalse();
    }

    @Test
    void shouldImplementExactlyOneSuite() {

        assertThat(RateLimitAccessMethods.interfaces(metadata(THROTTLE), flags(true)))
            .containsExactly(SpringTestClassNames.FT_RATE_THROTTLE_TEST);
        assertThat(RateLimitAccessMethods.interfaces(metadata(REJECT), flags(true)))
            .containsExactly(SpringTestClassNames.FT_RATE_LIMIT_TEST);
    }

    private static EntityMetadata metadata(final String onExceed) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName note = ClassName.get(PACKAGE, SIMPLE_NAME);
        final RateLimitConfig rateLimit = new RateLimitConfig(true, "1000/minute", "API_KEY", List.of(), 0, onExceed);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, note, note)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/notes", PatchInfo.defaults(), ApiMetaConfig.disabled(), rateLimit)
            .persistence("note", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean hasFindAll) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, hasFindAll, false),
            ControllerSurfaceFlags.Queries.NONE, ControllerSurfaceFlags.Writes.NONE, ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(false, false, false, false, true),
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
