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

package dev.daymor.ultimanexus.jvm.configuration.spring.graphql;

import graphql.GraphQL;
import graphql.scalars.ExtendedScalars;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.graphql.execution.DataFetcherExceptionResolver;
import org.springframework.graphql.execution.ReactiveSecurityDataFetcherExceptionResolver;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;
import org.springframework.graphql.execution.SecurityDataFetcherExceptionResolver;
import org.springframework.graphql.execution.SubscriptionExceptionResolver;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.ConnectionAssembler;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.FrameworkExceptionResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.GraphQlSubscriptionBridge;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.RelationshipBatchLoader;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.SubscriptionErrorResolver;

/**
 * Registers the support beans a generated GraphQL resolver depends on.
 *
 * <p>
 * Everything here is conditional on the GraphQL engine actually being on
 * the classpath, so an application that generates no GraphQL surface
 * pays nothing for this module being present in a starter.
 * </p>
 *
 * <p>
 * Both error seams are registered together on purpose: a
 * {@code DataFetcherExceptionResolver} cannot see a failure raised after
 * a subscription's publisher has been handed to the transport, so
 * registering only that one would leave subscription failures reported
 * as the engine's opaque default.
 * </p>
 *
 * <p>
 * The framework's resolver classifies every failure it is handed, reporting
 * an unrecognised one as a sanitised {@code INTERNAL_ERROR}. A method-security
 * refusal on a {@code @Secured} entity's resolver must reach the caller as
 * {@code UNAUTHORIZED} or {@code FORBIDDEN} instead, so when Spring Security
 * is present Spring for GraphQL's security resolver is registered here too,
 * explicitly ordered ahead of the framework's: which one sees an access
 * denial first must not depend on the order two auto-configurations happen
 * to be processed in.
 * </p>
 *
 * {@snippet :
 *
 * // Nothing to write — applying the starter is enough:
 * @GenerateStack
 * @ExposeGraphQl
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    FrameworkExceptionResolver
 * @since  0.9.0
 */
// The change-feed condition below is a bean condition, and a bean condition only sees definitions already
// processed — so this must run after the auto-configuration that registers the feed, or the subscription
// bridge silently never appears. It runs before Spring Boot's GraphQL security auto-configurations, so the
// ordered security resolver registered here is the one in the context and Boot's own, unordered, backs off.
@AutoConfiguration(
    afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.changefeed.ChangeFeedAutoConfig",
    beforeName = {
        GraphQlAutoConfig.BOOT_WEB_MVC_SECURITY, GraphQlAutoConfig.BOOT_WEB_FLUX_SECURITY
    })
@ConditionalOnClass(GraphQL.class)
public class GraphQlAutoConfig {

    /** Spring Boot's auto-configuration registering the servlet GraphQL security resolver. */
    static final String BOOT_WEB_MVC_SECURITY
        = "org.springframework.boot.graphql.autoconfigure.security.GraphQlWebMvcSecurityAutoConfiguration";

    /** Spring Boot's auto-configuration registering the reactive GraphQL security resolver. */
    static final String BOOT_WEB_FLUX_SECURITY
        = "org.springframework.boot.graphql.autoconfigure.security.GraphQlWebFluxSecurityAutoConfiguration";

    /** A type only Spring Security provides, whose presence the security resolvers need. */
    static final String SPRING_SECURITY_TYPE = "org.springframework.security.access.AccessDeniedException";

    /**
     * The order of the security resolver: ahead of the framework's catch-all
     * resolver, which classifies every failure it sees and is left unordered.
     */
    static final int SECURITY_RESOLVER_ORDER = Ordered.LOWEST_PRECEDENCE - 1;

    /**
     * Registers the coercings for the scalars the generated schema
     * declares.
     *
     * <p>
     * GraphQL's built-in scalars cover only {@code Int}, {@code Float},
     * {@code String}, {@code Boolean} and {@code ID}, so a 64-bit
     * identifier, a monetary amount, or a timestamp has no
     * representation without these. Declaring a scalar in the schema is
     * not enough — the engine refuses to build a schema whose scalar has
     * no runtime coercing — so the two must be registered together.
     * </p>
     *
     * @return the runtime-wiring configurer registering the scalars.
     */
    @Bean
    public RuntimeWiringConfigurer ultimaNexusGraphQlScalarsConfigurer() {

        return wiring -> wiring.scalar(ExtendedScalars.GraphQLLong)
            .scalar(ExtendedScalars.GraphQLBigDecimal)
            .scalar(ExtendedScalars.GraphQLBigInteger)
            .scalar(ExtendedScalars.Date)
            .scalar(ExtendedScalars.LocalTime)
            .scalar(ExtendedScalars.DateTime);
    }

    /**
     * Registers the resolver classifying an exception raised while
     * fetching a field.
     *
     * @return the data-fetcher exception resolver.
     */
    @Bean
    @Order
    @ConditionalOnMissingBean(FrameworkExceptionResolver.class)
    public DataFetcherExceptionResolver ultimaNexusGraphQlExceptionResolver() {

        return new FrameworkExceptionResolver();
    }

    /**
     * Registers the resolver classifying a failure that ends a
     * subscription stream.
     *
     * @return the subscription exception resolver.
     */
    @Bean
    @ConditionalOnMissingBean(SubscriptionErrorResolver.class)
    public SubscriptionExceptionResolver ultimaNexusGraphQlSubscriptionExceptionResolver() {

        return new SubscriptionErrorResolver();
    }

    /**
     * Registers the assembler rendering a framework page as a cursor
     * connection.
     *
     * <p>
     * The cursor encoder is taken from the context when an application
     * defines one, so a GraphQL cursor and a REST cursor stay
     * interchangeable; otherwise the framework default applies.
     * </p>
     *
     * @param  cursorEncoder the optional application-supplied encoder.
     * @return               the connection assembler.
     */
    @Bean
    @ConditionalOnMissingBean(ConnectionAssembler.class)
    public ConnectionAssembler ultimaNexusConnectionAssembler(final ObjectProvider<CursorEncoder> cursorEncoder) {

        return new ConnectionAssembler(cursorEncoder.getIfAvailable(Base64CursorEncoder::new));
    }

    /**
     * Registers the helper a generated {@code @BatchMapping} resolver
     * groups its batched relationship rows with.
     *
     * @return the relationship batch loader.
     */
    @Bean
    @ConditionalOnMissingBean(RelationshipBatchLoader.class)
    public RelationshipBatchLoader ultimaNexusRelationshipBatchLoader() {

        return new RelationshipBatchLoader();
    }

    /**
     * Registers the bridge serving a GraphQL subscription from the
     * entity's committed change feed.
     *
     * <p>
     * Conditional on a {@link ChangeFeedPort} bean rather than on its
     * class: the feed is only meaningful when an application actually
     * publishes domain events, and generating a subscription field
     * without one would leave it silently emitting nothing.
     * </p>
     *
     * @param  changeFeedPort the change feed to subscribe to.
     * @return                the subscription bridge.
     */
    @Bean
    @ConditionalOnBean(ChangeFeedPort.class)
    @ConditionalOnMissingBean(GraphQlSubscriptionBridge.class)
    public GraphQlSubscriptionBridge ultimaNexusGraphQlSubscriptionBridge(final ChangeFeedPort changeFeedPort) {

        return new GraphQlSubscriptionBridge(changeFeedPort);
    }

    /**
     * Registers the resolver reporting a method-security refusal on a
     * blocking application.
     *
     * <p>
     * It reads the caller from the thread-local security context the servlet
     * transport propagates to each data fetcher, and reports an
     * authentication failure, or an access denial to an anonymous caller, as
     * {@code UNAUTHORIZED}, and an access denial to an authenticated one as
     * {@code FORBIDDEN}.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = SPRING_SECURITY_TYPE)
    @ConditionalOnWebApplication(type = Type.SERVLET)
    static class ServletSecurityErrors {

        /**
         * Registers the servlet security resolver.
         *
         * @return the security exception resolver.
         */
        @Bean
        @Order(SECURITY_RESOLVER_ORDER)
        @ConditionalOnMissingBean(SecurityDataFetcherExceptionResolver.class)
        public SecurityDataFetcherExceptionResolver ultimaNexusGraphQlSecurityExceptionResolver() {

            return new SecurityDataFetcherExceptionResolver();
        }
    }

    /**
     * Registers the resolver reporting a method-security refusal on a
     * reactive application.
     *
     * <p>
     * The reactive peer of {@link ServletSecurityErrors}: a WebFlux request
     * carries its caller in the reactive security context rather than on
     * the thread, so the thread-local resolver would see every caller as
     * anonymous.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = SPRING_SECURITY_TYPE)
    @ConditionalOnWebApplication(type = Type.REACTIVE)
    static class ReactiveSecurityErrors {

        /**
         * Registers the reactive security resolver.
         *
         * @return the security exception resolver.
         */
        @Bean
        @Order(SECURITY_RESOLVER_ORDER)
        @ConditionalOnMissingBean(ReactiveSecurityDataFetcherExceptionResolver.class)
        public ReactiveSecurityDataFetcherExceptionResolver ultimaNexusGraphQlReactiveSecurityExceptionResolver() {

            return new ReactiveSecurityDataFetcherExceptionResolver();
        }
    }
}
