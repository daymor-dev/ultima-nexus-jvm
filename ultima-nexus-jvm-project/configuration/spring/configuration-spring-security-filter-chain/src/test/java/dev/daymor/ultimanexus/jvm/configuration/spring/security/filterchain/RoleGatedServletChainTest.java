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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleRequirement;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, through the servlet chain the framework generates and without method
 * security, that a role requirement contributed for a hand-written route is
 * enforced: {@code 401} with a problem body without a credential, {@code 403}
 * with one to a caller lacking the role, the request let through to a caller
 * holding it; that it only adds to what the other rules decide; and that no
 * spelling of the path slips past it.
 *
 * <p>
 * Driven through the chain's real filters. The caller's roles travel in a test
 * header read by a filter placed before the authorization filter, so no
 * authentication mechanism is needed to tell a signed-in caller from an
 * anonymous one; a request the chain lets through reaches the mock chain and
 * answers {@code 200}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RoleGatedServletChainTest {

    /** The header carrying the test caller's roles. */
    private static final String ROLES = "X-Test-Roles";

    /** The hand-written route the tests gate, with a path variable. */
    private static final String ACCEPT = "/api/suggestions/7/accept";

    /** The route pattern, relative to the API prefix. */
    private static final String ACCEPT_PATTERN = "/suggestions/{id}/accept";

    /** The collection route no requirement names. */
    private static final String COLLECTION = "/api/suggestions";

    /** The role the route needs. */
    private static final String ADMIN = "ADMIN";

    /** The trail base path an entity's history contribution guards. */
    private static final String HISTORY_BASE = "/ledgers/*/history";

    /** A restore of an earlier revision, below the trail base path. */
    private static final String RESTORE = "/api/ledgers/7/history/2/restore";

    /** The trail itself. */
    private static final String TRAIL = "/api/ledgers/7/history";

    /** The bean name of the trail contribution. */
    private static final String RESTORE_RULES = "restoreRules";

    /** The role that may read a trail. */
    private static final String AUDITOR = "AUDITOR";

    /** The role of an ordinary signed-in caller. */
    private static final String USER = "USER";

    /** The verb the route is gated for. */
    private static final String POST = "POST";

    /** The verb the route is not gated for. */
    private static final String GET = "GET";

    /** A route a requirement names for every method. */
    private static final String OPS = "/api/ops/restart";

    /** The problem media type. */
    private static final String PROBLEM = "application/problem+json";

    /** The servlet chain with the route gated for {@code ADMIN} on {@code POST}. */
    private final WebApplicationContextRunner servlet = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class)
        .withBean(HttpSecurityCustomizer.class,
            () -> http -> http.addFilterBefore(new RolesFromHeader(), AuthorizationFilter.class))
        .withBean(RoleGatedEndpointContribution.class,
            () -> () -> List.of(RoleRequirement.ofMethod(POST, ACCEPT_PATTERN, ADMIN),
                RoleRequirement.of("/ops/restart", ADMIN)))
        .withBean("internalGate", RoleGatedEndpointContribution.class,
            () -> RoleGatedEndpointContribution.atApplicationRoot(List.of(RoleRequirement.of("/internal/**", ADMIN))));

    /** Without a credential the gated route answers 401 with the framework's problem body. */
    @Test
    void shouldAnswerUnauthorizedWithProblemBodyWhenAnonymous() {

        servlet.run(context -> {

            final MockHttpServletResponse response = send(context.getBean(SecurityFilterChain.class), POST, ACCEPT);

            assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
            assertThat(response.getContentType()).isEqualTo(PROBLEM);
            assertThat(response.getContentAsString()).contains("\"code\":\"authentication_required\"")
                .contains("\"status\":401");
        });
    }

    /** A caller without the role is refused with 403 and a problem body that does not echo anything. */
    @Test
    void shouldAnswerForbiddenWithProblemBodyWhenCallerLacksTheRole() {

        servlet.run(context -> {

            final MockHttpServletResponse response
                = send(context.getBean(SecurityFilterChain.class), POST, ACCEPT, USER);

            assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
            assertThat(response.getContentType()).isEqualTo(PROBLEM);
            assertThat(response.getContentAsString()).contains("\"code\":\"access_denied\"").contains("\"status\":403");
        });
    }

    /** A caller holding the role reaches the controller. */
    @Test
    void shouldLetCallerWithTheRoleThrough() {

        servlet.run(context -> assertThat(
            send(context.getBean(SecurityFilterChain.class), POST, ACCEPT, USER, ADMIN).getStatus())
            .isEqualTo(HttpServletResponse.SC_OK));
    }

    /** A requirement for one verb leaves the other verbs of the route to the other rules. */
    @Test
    void shouldGateOnlyTheNamedMethod() {

        servlet
            .run(context -> assertThat(send(context.getBean(SecurityFilterChain.class), GET, ACCEPT, USER).getStatus())
                .isEqualTo(HttpServletResponse.SC_OK));
    }

    /** A requirement naming no method gates every method. */
    @Test
    void shouldGateEveryMethodWhenNoneIsNamed() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(Arrays.asList(GET, POST, "DELETE", "PUT", "PATCH", "HEAD", "OPTIONS"))
                .allSatisfy(method -> assertThat(send(chain, method, OPS, USER).getStatus())
                    .isEqualTo(HttpServletResponse.SC_FORBIDDEN));
        });
    }

    /** The default is unchanged: a route nobody gated stays open to any signed-in caller, not denied. */
    @Test
    void shouldOnlyAddRequirementAndNeverDenyUnnamedRoutes() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(send(chain, GET, COLLECTION, USER).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
            assertThat(send(chain, POST, COLLECTION, USER).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
            assertThat(send(chain, GET, COLLECTION).getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        });
    }

    /** A route declared at the application root is gated where it is served, not below the API prefix. */
    @Test
    void shouldGateApplicationRootRouteWithoutPrefix() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(send(chain, GET, "/internal/status", USER).getStatus())
                .isEqualTo(HttpServletResponse.SC_FORBIDDEN);
            assertThat(send(chain, GET, "/api/internal/status", USER).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
        });
    }

    /** The spelling in capitals, or with a trailing slash, is the gated route too. */
    @Test
    void shouldGateTheCaseAndTrailingSlashSpellings() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(List.of(ACCEPT + "/", "/API/SUGGESTIONS/7/ACCEPT", "/Api/Suggestions/7/Accept/"))
                .allSatisfy(path -> assertThat(send(chain, POST, path, USER).getStatus())
                    .isEqualTo(HttpServletResponse.SC_FORBIDDEN));
        });
    }

    /** Spellings the container could normalise onto the gated route are refused before any matcher runs. */
    @Test
    void shouldRefuseSpellingsThatNormaliseOntoTheGatedRoute() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(List.of(ACCEPT + ";a=b", "/api/suggestions/7;x=y/accept", "/api//suggestions/7/accept",
                "/api/suggestions/./7/accept", "/api/other/../suggestions/7/accept", "/api/suggestions/7%2Faccept",
                "/api/suggestions/7/accept%00", "/api/suggestions/7/accept\\"))
                .allSatisfy(path -> assertThat(send(chain, POST, path, ADMIN).getStatus())
                    .isEqualTo(HttpServletResponse.SC_BAD_REQUEST));
        });
    }

    /** A requirement and a public declaration of the same route: the stricter one wins. */
    @Test
    void shouldPreferRequirementOverPublicDeclaration() {

        servlet.withBean("publicAccept", PublicEndpointContribution.class, () -> () -> List.of(ACCEPT_PATTERN))
            .run(context -> assertThat(send(context.getBean(SecurityFilterChain.class), POST, ACCEPT).getStatus())
                .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    /** A requirement out-ranks the broader entity rule that would otherwise cover the route. */
    @Test
    void shouldPreferTheRequirementOverTheEntityRule() {

        servlet
            .withBean("suggestionRules", EntitySecurityContribution.class,
                () -> entity("/suggestions", new SecurityContributionRules(List.of(), List.of(USER), List.of(), true)))
            .run(context -> {

                final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

                assertThat(send(chain, POST, ACCEPT, USER).getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
                assertThat(send(chain, POST, COLLECTION, USER).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
            });
    }

    /** With nothing contributed the chain is exactly the one it was. */
    @Test
    void shouldChangeNothingWhenNoRequirementIsContributed() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
            .withUserConfiguration(WebSecurityBootstrap.class)
            .withBean(HttpSecurityCustomizer.class,
                () -> http -> http.addFilterBefore(new RolesFromHeader(), AuthorizationFilter.class))
            .run(context -> assertThat(send(context.getBean(SecurityFilterChain.class), POST, ACCEPT, USER).getStatus())
                .isEqualTo(HttpServletResponse.SC_OK));
    }

    /** A write that also needs a second role is granted only to a caller holding one role of each list. */
    @Test
    void shouldDemandBothRoleListsWhenWriteAlsoRequiresRoles() {

        servlet
            .withBean(RESTORE_RULES, EntitySecurityContribution.class, () -> entity(HISTORY_BASE,
                new SecurityContributionRules(List.of(AUDITOR), List.of(USER), List.of(USER), true), List.of(AUDITOR)))
            .run(context -> {

                final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

                assertThat(send(chain, POST, RESTORE, USER).getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
                assertThat(send(chain, POST, RESTORE, AUDITOR).getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
                assertThat(send(chain, POST, RESTORE, USER, AUDITOR).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
                assertThat(send(chain, GET, TRAIL, AUDITOR).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
            });
    }

    /** With no write role named, the second list still applies on top of being signed in. */
    @Test
    void shouldDemandTheSecondListWhenWriteRolesAreOpenToAnySignedInCaller() {

        servlet
            .withBean(RESTORE_RULES, EntitySecurityContribution.class,
                () -> entity(HISTORY_BASE, new SecurityContributionRules(List.of(), List.of(), List.of(), true),
                    List.of(AUDITOR)))
            .run(context -> {

                final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

                assertThat(send(chain, POST, RESTORE).getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
                assertThat(send(chain, POST, RESTORE, USER).getStatus()).isEqualTo(HttpServletResponse.SC_FORBIDDEN);
                assertThat(send(chain, POST, RESTORE, AUDITOR).getStatus()).isEqualTo(HttpServletResponse.SC_OK);
            });
    }

    private static EntitySecurityContribution entity(final String basePath, final SecurityContributionRules rules) {

        return entity(basePath, rules, List.of());
    }

    private static EntitySecurityContribution entity(
        final String basePath, final SecurityContributionRules rules, final List<String> writeAlsoRequires) {

        return new EntitySecurityContribution() {

            @Override
            public String entityName() {

                return "Suggestion";
            }

            @Override
            public String basePath() {

                return basePath;
            }

            @Override
            public SecurityContributionRules rules() {

                return rules;
            }

            @Override
            public List<String> writeAlsoRequires() {

                return writeAlsoRequires;
            }
        };
    }

    private static MockHttpServletResponse send(
        final SecurityFilterChain chain, final String method, final String path, final String... roles)
        throws IOException, ServletException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(request(method, path, roles), response, new MockFilterChain());

        return response;
    }

    private static MockHttpServletRequest request(final String method, final String path, final String... roles) {

        final MockHttpServletRequest request = new MockHttpServletRequest(method, path);

        if (roles.length > 0) {

            request.addHeader(ROLES, String.join(",", roles));
        }
        return request;
    }

    /** Signs the request in with the roles of the test header, standing in for a real authentication mechanism. */
    private static final class RolesFromHeader extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(
            final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain)
            throws ServletException, IOException {

            final String roles = request.getHeader(ROLES);

            if (roles != null) {

                final List<String> authorities = Arrays.stream(roles.split(",")).map(role -> "ROLE_" + role).toList();
                SecurityContextHolder.getContext()
                    .setAuthentication(UsernamePasswordAuthenticationToken.authenticated("caller", "n/a",
                        AuthorityUtils.createAuthorityList(authorities.toArray(String[]::new))));
            }
            chain.doFilter(request, response);
        }
    }

    /** Enables Spring Security so the {@code HttpSecurity} builder exists. */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // no-op
    }
}
