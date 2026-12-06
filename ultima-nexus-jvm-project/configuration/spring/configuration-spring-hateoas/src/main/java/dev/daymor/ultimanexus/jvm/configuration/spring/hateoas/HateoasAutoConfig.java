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

package dev.daymor.ultimanexus.jvm.configuration.spring.hateoas;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.hateoas.config.EnableHypermediaSupport.HypermediaType;

import dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas.HateoasLinkContextResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas.LinkContributionRegistry;

/**
 * Spring Boot auto-configuration that turns on the framework's
 * HATEOAS surface for an application.
 *
 * <p>
 * Both {@link HypermediaType#HAL HAL} and
 * {@link HypermediaType#HAL_FORMS HAL-FORMS} are registered.
 * Spring MVC's content negotiation picks the response shape
 * from the request {@code Accept} header — clients that ask for
 * {@code application/prs.hal-forms+json} receive
 * {@code _templates}-decorated payloads, every other HAL-aware
 * client gets the lowest-common-denominator HAL representation.
 * </p>
 *
 * <p>
 * The auto-config gates on Spring HATEOAS being on the classpath,
 * so applications that do not depend on this module incur zero
 * cost. It registers two beans the framework's HATEOAS surface
 * relies on at request time:
 * </p>
 * <ul>
 * <li>{@link HateoasLinkContextResolver} — resolves the
 * {@code scheme://host[:port]/contextPath} prefix the generated
 * link builders prepend to every URL.</li>
 * <li>{@link LinkContributionRegistry} — indexes every
 * {@link LinkContribution} bean the application registered, so a
 * generated {@code {Entity}LinkBuilder} can fetch the
 * contributions applicable to its entity once at construction
 * time and avoid any per-request bean lookup.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(EnableHypermediaSupport.class)
@EnableConfigurationProperties(WebPathProperties.class)
@EnableHypermediaSupport(type = {
    HypermediaType.HAL, HypermediaType.HAL_FORMS
})
public class HateoasAutoConfig {

    /**
     * Registers the singleton resolver generated controllers
     * call once per request to obtain the
     * {@code scheme://host[:port]/contextPath} prefix all
     * HATEOAS links share.
     *
     * <p>
     * Conditional so applications can override the resolver
     * with a custom implementation — e.g. one that strips the
     * context path for a gateway-fronted topology, or that
     * substitutes a CDN host for static-asset links — by
     * declaring their own {@link HateoasLinkContextResolver}
     * {@code @Bean}.
     * </p>
     *
     * @param  webPathProperties the resolved web-path properties supplying the
     *                           API prefix the links target.
     * @return                   The default resolver bean.
     */
    @Bean
    @ConditionalOnMissingBean
    public HateoasLinkContextResolver hateoasLinkContextResolver(final WebPathProperties webPathProperties) {

        return new HateoasLinkContextResolver(webPathProperties.resolvedApiPrefix());
    }

    /**
     * Registers the singleton registry that groups every
     * {@link LinkContribution} bean by the entity type it
     * targets.
     *
     * <p>
     * Fed via an {@link ObjectProvider} so the registry exists
     * even when no contribution beans are registered (the
     * common case for applications that do not customise their
     * link surface). Conditional so applications can replace the
     * registry with an alternative grouping strategy by
     * declaring their own {@link LinkContributionRegistry}
     * {@code @Bean}.
     * </p>
     *
     * @param  contributions Every {@link LinkContribution} bean
     *                       Spring discovered; iteration order
     *                       (which the registry preserves)
     *                       follows {@code @Order} when set,
     *                       otherwise stable bean-name order.
     * @return               The default registry bean.
     */
    @Bean
    @ConditionalOnMissingBean
    public
        LinkContributionRegistry linkContributionRegistry(final ObjectProvider<LinkContribution<?, ?>> contributions) {

        final List<LinkContribution<?, ?>> ordered = contributions.orderedStream().toList();
        return new LinkContributionRegistry(ordered);
    }
}
