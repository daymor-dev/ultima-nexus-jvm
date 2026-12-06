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

import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleRequirement;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reactive peer of {@link RoleGatedServletChainTest}: proves, through the
 * WebFlux chain the framework generates, that a role requirement contributed
 * for a hand-written route is enforced with the framework's problem bodies, only
 * adds to what the other rules decide, and is not bypassed by the case or the
 * trailing slash of the path.
 *
 * <p>
 * The caller's roles travel in a test header read by a web filter standing in
 * for the authentication mechanism; an exchange the chain lets through reaches
 * the terminal filter and answers {@code 200}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RoleGatedReactiveChainTest {

    /** The header carrying the test caller's roles. */
    private static final String ROLES = "X-Test-Roles";

    /** The hand-written route the tests gate. */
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
    private static final HttpMethod POST = HttpMethod.POST;

    /** The verb the route is not gated for. */
    private static final HttpMethod GET = HttpMethod.GET;

    /** A route a requirement names for every method. */
    private static final String OPS = "/api/ops/restart";

    /** The reactive chain with the route gated for {@code ADMIN} on {@code POST}. */
    private final ReactiveWebApplicationContextRunner reactive = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class))
        .withBean(ServerHttpSecurityCustomizer.class,
            () -> http -> http.addFilterAt(rolesFromHeader(), SecurityWebFiltersOrder.AUTHENTICATION))
        .withBean(RoleGatedEndpointContribution.class,
            () -> () -> List.of(RoleRequirement.ofMethod("POST", ACCEPT_PATTERN, ADMIN),
                RoleRequirement.of("/ops/restart", ADMIN)))
        .withBean("internalGate", RoleGatedEndpointContribution.class,
            () -> RoleGatedEndpointContribution.atApplicationRoot(List.of(RoleRequirement.of("/internal/**", ADMIN))));

    /** Without a credential the gated route answers 401 with the framework's problem body. */
    @Test
    void shouldAnswerUnauthorizedWithProblemBodyWhenAnonymous() {

        reactive.run(context -> {

            final Answer answer = send(context.getBean(SecurityWebFilterChain.class), POST, ACCEPT);

            assertThat(answer.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(answer.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(answer.body()).contains("\"code\":\"authentication_required\"").contains("\"status\":401");
        });
    }

    /** A caller without the role is refused with 403 and a problem body. */
    @Test
    void shouldAnswerForbiddenWithProblemBodyWhenCallerLacksTheRole() {

        reactive.run(context -> {

            final Answer answer = send(context.getBean(SecurityWebFilterChain.class), POST, ACCEPT, USER);

            assertThat(answer.status()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(answer.contentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
            assertThat(answer.body()).contains("\"code\":\"access_denied\"").contains("\"status\":403");
        });
    }

    /** A caller holding the role reaches the controller. */
    @Test
    void shouldLetCallerWithTheRoleThrough() {

        reactive.run(context -> assertThat(
            send(context.getBean(SecurityWebFilterChain.class), POST, ACCEPT, USER, ADMIN).status())
            .isEqualTo(HttpStatus.OK));
    }

    /** A requirement for one verb leaves the other verbs of the route to the other rules. */
    @Test
    void shouldGateOnlyTheNamedMethod() {

        reactive
            .run(context -> assertThat(send(context.getBean(SecurityWebFilterChain.class), GET, ACCEPT, USER).status())
                .isEqualTo(HttpStatus.OK));
    }

    /** A requirement naming no method gates every method. */
    @Test
    void shouldGateEveryMethodWhenNoneIsNamed() {

        reactive.run(context -> {

            final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

            assertThat(Arrays.asList(GET, POST, HttpMethod.DELETE, HttpMethod.PUT, HttpMethod.PATCH)).allSatisfy(
                method -> assertThat(send(chain, method, OPS, USER).status()).isEqualTo(HttpStatus.FORBIDDEN));
        });
    }

    /** The default is unchanged: a route nobody gated stays open to any signed-in caller, not denied. */
    @Test
    void shouldOnlyAddRequirementAndNeverDenyUnnamedRoutes() {

        reactive.run(context -> {

            final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

            assertThat(send(chain, GET, COLLECTION, USER).status()).isEqualTo(HttpStatus.OK);
            assertThat(send(chain, POST, COLLECTION, USER).status()).isEqualTo(HttpStatus.OK);
            assertThat(send(chain, GET, COLLECTION).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
        });
    }

    /** A route declared at the application root is gated where it is served, not below the API prefix. */
    @Test
    void shouldGateApplicationRootRouteWithoutPrefix() {

        reactive.run(context -> {

            final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

            assertThat(send(chain, GET, "/internal/status", USER).status()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(send(chain, GET, "/api/internal/status", USER).status()).isEqualTo(HttpStatus.OK);
        });
    }

    /** The spelling in capitals, or with a trailing slash, is the gated route too. */
    @Test
    void shouldGateTheCaseAndTrailingSlashSpellings() {

        reactive.run(context -> {

            final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

            assertThat(List.of(ACCEPT + "/", "/API/SUGGESTIONS/7/ACCEPT", "/Api/Suggestions/7/Accept/"))
                .allSatisfy(path -> assertThat(send(chain, POST, path, USER).status()).isEqualTo(HttpStatus.FORBIDDEN));
        });
    }

    /** A matrix parameter never presents the route under a spelling the gate does not know. */
    @Test
    void shouldRefuseMatrixParameterOnTheGatedRoute() {

        reactive.run(context -> assertThat(
            send(context.getBean(SecurityWebFilterChain.class), POST, ACCEPT + ";a=b", USER).status()
                .is4xxClientError())
            .isTrue());
    }

    /** A requirement and a public declaration of the same route: the stricter one wins. */
    @Test
    void shouldPreferRequirementOverPublicDeclaration() {

        reactive.withBean("publicAccept", PublicEndpointContribution.class, () -> () -> List.of(ACCEPT_PATTERN))
            .run(context -> assertThat(send(context.getBean(SecurityWebFilterChain.class), POST, ACCEPT).status())
                .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    /** A requirement out-ranks the broader entity rule that would otherwise cover the route. */
    @Test
    void shouldPreferTheRequirementOverTheEntityRule() {

        reactive
            .withBean("suggestionRules", EntitySecurityContribution.class,
                () -> entity("/suggestions", new SecurityContributionRules(List.of(), List.of(USER), List.of(), true)))
            .run(context -> {

                final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

                assertThat(send(chain, POST, ACCEPT, USER).status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(send(chain, POST, COLLECTION, USER).status()).isEqualTo(HttpStatus.OK);
            });
    }

    /** With nothing contributed the chain is exactly the one it was. */
    @Test
    void shouldChangeNothingWhenNoRequirementIsContributed() {

        new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class))
            .withBean(ServerHttpSecurityCustomizer.class,
                () -> http -> http.addFilterAt(rolesFromHeader(), SecurityWebFiltersOrder.AUTHENTICATION))
            .run(context -> assertThat(send(context.getBean(SecurityWebFilterChain.class), POST, ACCEPT, USER).status())
                .isEqualTo(HttpStatus.OK));
    }

    /** A write that also needs a second role is granted only to a caller holding one role of each list. */
    @Test
    void shouldDemandBothRoleListsWhenWriteAlsoRequiresRoles() {

        reactive
            .withBean(RESTORE_RULES, EntitySecurityContribution.class, () -> entity(HISTORY_BASE,
                new SecurityContributionRules(List.of(AUDITOR), List.of(USER), List.of(USER), true), List.of(AUDITOR)))
            .run(context -> {

                final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

                assertThat(send(chain, POST, RESTORE, USER).status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(send(chain, POST, RESTORE, AUDITOR).status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(send(chain, POST, RESTORE, USER, AUDITOR).status()).isEqualTo(HttpStatus.OK);
                assertThat(send(chain, GET, TRAIL, AUDITOR).status()).isEqualTo(HttpStatus.OK);
            });
    }

    /** With no write role named, the second list still applies on top of being signed in. */
    @Test
    void shouldDemandTheSecondListWhenWriteRolesAreOpenToAnySignedInCaller() {

        reactive
            .withBean(RESTORE_RULES, EntitySecurityContribution.class,
                () -> entity(HISTORY_BASE, new SecurityContributionRules(List.of(), List.of(), List.of(), true),
                    List.of(AUDITOR)))
            .run(context -> {

                final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

                assertThat(send(chain, POST, RESTORE).status()).isEqualTo(HttpStatus.UNAUTHORIZED);
                assertThat(send(chain, POST, RESTORE, USER).status()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(send(chain, POST, RESTORE, AUDITOR).status()).isEqualTo(HttpStatus.OK);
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

    private static Answer send(
        final SecurityWebFilterChain chain, final HttpMethod method, final String path, final String... roles) {

        final MockServerHttpRequest.BaseBuilder<?> builder = MockServerHttpRequest.method(method, path);

        if (roles.length > 0) {

            builder.header(ROLES, String.join(",", roles));
        }

        final MockServerWebExchange exchange = MockServerWebExchange.from(builder);
        new WebFilterChainProxy(chain)
            .filter(exchange, passed -> Mono.fromRunnable(() -> passed.getResponse().setStatusCode(HttpStatus.OK)))
            .block();

        final HttpStatus status = HttpStatus.valueOf(exchange.getResponse().getStatusCode().value());

        return new Answer(status, exchange.getResponse().getHeaders().getContentType(), body(exchange));
    }

    private static String body(final MockServerWebExchange exchange) {

        if (exchange.getResponse().getHeaders().getContentType() == null) {

            return "";
        }
        return exchange.getResponse().getBodyAsString().block();
    }

    /**
     * Signs the exchange in with the roles of the test header, standing in for a real authentication mechanism.
     *
     * @return The filter.
     */
    private static WebFilter rolesFromHeader() {

        return (exchange, chain) -> {

            final String roles = exchange.getRequest().getHeaders().getFirst(ROLES);

            if (roles == null) {

                return chain.filter(exchange);
            }

            final String[] authorities
                = Arrays.stream(roles.split(",")).map(role -> "ROLE_" + role).toArray(String[]::new);

            return chain.filter(exchange)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(UsernamePasswordAuthenticationToken
                    .authenticated("caller", "n/a", AuthorityUtils.createAuthorityList(authorities))));
        };
    }

    /**
     * What the chain answered with.
     *
     * @param status      The status.
     * @param contentType The media type of the body, or {@code null} when it has none.
     * @param body        The body, empty when the request was let through.
     */
    private record Answer(HttpStatus status, @Nullable MediaType contentType, String body) {

    }
}
