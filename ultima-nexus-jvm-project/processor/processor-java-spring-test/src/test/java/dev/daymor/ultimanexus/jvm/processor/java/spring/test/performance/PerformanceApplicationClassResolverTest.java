/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ApplicationClassOption;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateApplicationLocator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PerformanceApplicationClassResolver}, covering the host-free main class.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PerformanceApplicationClassResolverTest {

    /** The entity under test. */
    private static final String ORDER = "com.example.shop.Order";

    /** The main class the build names. */
    private static final String SHOP_APPLICATION = "com.example.shop.ShopApplication";

    /** The options naming it. */
    private static final Map<String, String> NAMED = Map.of(ApplicationClassOption.OPTION, SHOP_APPLICATION);

    private static FakeSourceType plain(final String fqn) {

        return FakeSourceType.of(fqn, SourceShape.RECORD, List.of(), List.of());
    }

    @Test
    void shouldPointAtTheMainClassNamedByTheBuildWhenNoHostDeclaresOne() {

        final FakeSourceType entity = plain(ORDER);

        assertThat(PerformanceApplicationClassResolver.resolve(entity, List.of(entity), NAMED))
            .hasToString(SHOP_APPLICATION);
    }

    @Test
    void shouldResolveNothingWithoutHostOrOption() {

        final FakeSourceType entity = plain(ORDER);

        assertThat(PerformanceApplicationClassResolver.resolve(entity, List.of(entity), Map.of())).isNull();
    }

    @Test
    void shouldPreferTheEnclosingGenerateApplicationHost() {

        final FakeSourceType host = plain("com.example.shop.Billing")
            .withAnnotation(FakeSourceAnnotation.of(GenerateApplicationLocator.GENERATE_APPLICATION_FQN));

        assertThat(PerformanceApplicationClassResolver.resolve(host, List.of(host), NAMED))
            .hasToString("com.example.shop.BillingApplication");
    }
}
