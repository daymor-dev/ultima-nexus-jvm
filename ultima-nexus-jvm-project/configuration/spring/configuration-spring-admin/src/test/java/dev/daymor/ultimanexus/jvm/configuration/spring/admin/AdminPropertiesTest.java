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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class AdminPropertiesTest {

    /** The route prefix. */
    private static final String PATH = "/admin";

    /** The longest retention the settings accept. */
    private static final Duration LONGEST = Duration.ofDays(7);

    private static AdminProperties.Group none() {

        return new AdminProperties.Group(null);
    }

    private static AdminProperties with(final String path, final Duration timeout) {

        return new AdminProperties(path, none(), none(), none(), timeout, false, AdminFixtures.RETENTION);
    }

    @Test
    void shouldCloseTheGroupWhenNoRoleIsSet() {

        assertThat(none().authority()).isNull();
    }

    @Test
    void shouldPrefixTheRoleWhenItCarriesNoPrefix() {

        assertThat(new AdminProperties.Group("OPERATOR").authority()).isEqualTo(AdminFixtures.OPERATOR_AUTHORITY);
    }

    @Test
    void shouldKeepTheRoleWhenItCarriesThePrefix() {

        assertThat(new AdminProperties.Group(" ROLE_OPERATOR ").authority())
            .isEqualTo(AdminFixtures.OPERATOR_AUTHORITY);
    }

    @Test
    void shouldRefuseBlankRoleSoGroupIsNeverOpenedByAccident() {

        assertThatIllegalArgumentException().isThrownBy(() -> new AdminProperties.Group(" "));
    }

    @Test
    void shouldRefusePathWithoutLeadingSlash() {

        assertThatIllegalArgumentException().isThrownBy(() -> with("admin", Duration.ofSeconds(1)));
    }

    @Test
    void shouldRefusePathWithTrailingSlash() {

        assertThatIllegalArgumentException().isThrownBy(() -> with("/admin/", Duration.ofSeconds(1)));
    }

    @Test
    void shouldRefuseNonPositiveRunTimeout() {

        assertThatIllegalArgumentException().isThrownBy(() -> with(AdminFixtures.PATH, Duration.ZERO));
    }

    @Test
    void shouldRefuseRunTimeoutBeyondTheBound() {

        assertThatIllegalArgumentException().isThrownBy(() -> with(AdminFixtures.PATH, AdminFixtures.TOO_LONG));
    }

    @Test
    void shouldRefuseRetentionThatIsNotPositive() {

        assertThatIllegalArgumentException().isThrownBy(() -> withRetention(Duration.ZERO));
        assertThatIllegalArgumentException().isThrownBy(() -> withRetention(Duration.ofSeconds(-1)));
    }

    @Test
    void shouldRefuseRetentionBeyondTheLongestAndAcceptTheLongest() {

        assertThatIllegalArgumentException().isThrownBy(() -> withRetention(LONGEST.plusSeconds(1)));
        assertThat(withRetention(LONGEST).runRetention()).isEqualTo(LONGEST);
    }

    private static AdminProperties withRetention(final Duration retention) {

        return new AdminProperties(PATH, none(), none(), none(), Duration.ofSeconds(1), false, retention);
    }
}
