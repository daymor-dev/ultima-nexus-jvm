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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TenantResolverOption}: the build names the resolver the generated suites are written for,
 * the header resolver when it names none, and a value naming no resolver fails instead of falling back.
 *
 * @author Malcolm Rozé
 */
class TenantResolverOptionTest {

    @Test
    void shouldResolveHeaderWhenOptionIsAbsent() {

        assertThat(TenantResolverOption.from(Map.of())).isEqualTo(TenantResolverOption.HEADER);
    }

    @Test
    void shouldResolveClaimIgnoringCaseWhenOptionNamesIt() {

        final TenantResolverOption resolver = TenantResolverOption.from(Map.of(TenantResolverOption.OPTION, " claim "));

        assertThat(resolver).isEqualTo(TenantResolverOption.CLAIM);
        assertThat(resolver.tenantFromToken()).isTrue();
    }

    @Test
    void shouldFailNamingTheValueWhenOptionNamesNoResolver() {

        assertThatThrownBy(() -> TenantResolverOption.from(Map.of(TenantResolverOption.OPTION, "CLAIMS")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("-Aultimanexus.tenancy.resolver=CLAIMS")
            .hasMessageContaining("HEADER or CLAIM");
    }
}
