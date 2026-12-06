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

package dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * SPI seam for attaching extra hypermedia links to a generated
 * entity response without subclassing the generated controller.
 *
 * <p>
 * The framework's generated {@code {Entity}LinkBuilder} produces
 * the canonical {@code self}, collection, page-navigation and
 * write-affordance links for an entity. Application code that
 * needs to attach further links — a domain-specific action, an
 * authorization-conditional link, a relationship navigation —
 * implements this contract and registers the implementation as
 * a Spring {@code @Component}; the generated controller picks up
 * every matching contribution at request time and merges its
 * output with the canonical link set.
 * </p>
 *
 * <p>
 * The contract is deliberately framework-agnostic: it returns a
 * vendor-neutral {@link LinkBag} rather than a Spring HATEOAS
 * {@code Link}. The Spring MVC infrastructure layer translates
 * the bag into the active hypermedia format (HAL, HAL-FORMS,
 * etc.) at serialization time. This keeps the contract usable
 * from non-MVC stacks (WebFlux, future Quarkus / Micronaut
 * integrations) without modification.
 * </p>
 *
 * <p>
 * Contributions are scoped to a specific entity type via the
 * {@code I} and {@code M} type parameters, so Spring's bean
 * factory can match contributions to the entity they apply to
 * with a generic-typed lookup; the bean container instantiates
 * one contribution per matching combination automatically.
 * </p>
 *
 * @param  <I> The entity identifier type.
 * @param  <M> The entity type being decorated with extra links.
 * @author     Malcolm Rozé
 * @see        Identifiable
 * @since      0.9.0
 */
@FunctionalInterface
public interface LinkContribution<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the additional links to attach to {@code entity}'s
     * representation, given a per-request URL prefix.
     *
     * @param  entity    The entity instance the response is shaping.
     * @param  urlPrefix The fully-resolved {@code scheme://host[:port]/contextPath}
     *                   prefix for the current request, computed once and reused
     *                   across every link in the response.
     * @return           A {@link LinkBag} of zero or more links; never {@code null}.
     *                   Returning an empty bag is the canonical "no contribution"
     *                   answer.
     */
    LinkBag contribute(M entity, String urlPrefix);
}
