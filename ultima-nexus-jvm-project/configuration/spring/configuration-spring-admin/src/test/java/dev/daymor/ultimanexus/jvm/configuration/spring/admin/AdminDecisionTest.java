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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

import static org.assertj.core.api.Assertions.assertThat;

class AdminDecisionTest {

    /** A fixture of the test. */
    private static final String USER = "user";

    /** A fixture of the test. */
    private static final String SECRET = "secret";

    /** A fixture of the test. */
    private static final String AUTHORITY = AdminFixtures.OPERATOR_AUTHORITY;

    @Test
    void shouldAnswerUnauthenticatedWhenThereIsNoCaller() {

        assertThat(AdminDecision.of(null, AUTHORITY)).isEqualTo(AdminDecision.UNAUTHENTICATED);
    }

    @Test
    void shouldAnswerUnauthenticatedWhenTheCallerIsAnonymous() {

        final AnonymousAuthenticationToken anonymous = new AnonymousAuthenticationToken("key", "anonymous",
            AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

        assertThat(AdminDecision.of(anonymous, AUTHORITY)).isEqualTo(AdminDecision.UNAUTHENTICATED);
    }

    @Test
    void shouldAnswerUnauthenticatedWhenTheCallerIsNotAuthenticated() {

        final UsernamePasswordAuthenticationToken unproven = new UsernamePasswordAuthenticationToken(USER, SECRET);

        assertThat(AdminDecision.of(unproven, AUTHORITY)).isEqualTo(AdminDecision.UNAUTHENTICATED);
    }

    @Test
    void shouldAnswerForbiddenWhenTheCallerLacksTheAuthority() {

        final TestingAuthenticationToken user
            = new TestingAuthenticationToken(USER, SECRET, List.of(() -> AdminFixtures.USER_AUTHORITY));

        assertThat(AdminDecision.of(user, AUTHORITY)).isEqualTo(AdminDecision.FORBIDDEN);
    }

    @Test
    void shouldAllowWhenTheCallerHoldsTheAuthority() {

        final TestingAuthenticationToken operator = new TestingAuthenticationToken("op", SECRET, AUTHORITY);

        assertThat(AdminDecision.of(operator, AUTHORITY)).isEqualTo(AdminDecision.ALLOWED);
    }
}
