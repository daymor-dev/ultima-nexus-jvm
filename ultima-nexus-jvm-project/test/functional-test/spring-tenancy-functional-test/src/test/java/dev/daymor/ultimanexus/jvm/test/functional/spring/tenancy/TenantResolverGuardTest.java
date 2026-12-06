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

package dev.daymor.ultimanexus.jvm.test.functional.spring.tenancy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TenantResolverGuard}: a suite generated for one tenant resolver refuses to run against an
 * application configured with another, and runs when the two agree.
 *
 * @author Malcolm Rozé
 */
class TenantResolverGuardTest {

    /** The claim resolver. */
    private static final String CLAIM = "CLAIM";

    /** The header resolver. */
    private static final String HEADER = "HEADER";

    @Test
    void shouldFailNamingBothSettingsWhenApplicationResolvesAnotherWay() {

        assertThatThrownBy(() -> TenantResolverGuard.require(CLAIM, HEADER)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("ultima-nexus.tenancy.resolver=CLAIM")
            .hasMessageContaining("ultimanexus.tenancy.resolver processor option")
            .hasMessageContaining("ultima-nexus.tenancy.resolver=HEADER");
    }

    @Test
    void shouldFailWhenHeaderSuiteRunsAgainstClaimApplication() {

        assertThatThrownBy(() -> TenantResolverGuard.require(HEADER, CLAIM)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldPassWhenApplicationResolvesAsGeneratedIgnoringCase() {

        assertThatCode(() -> TenantResolverGuard.require(CLAIM, " claim ")).doesNotThrowAnyException();
    }
}
