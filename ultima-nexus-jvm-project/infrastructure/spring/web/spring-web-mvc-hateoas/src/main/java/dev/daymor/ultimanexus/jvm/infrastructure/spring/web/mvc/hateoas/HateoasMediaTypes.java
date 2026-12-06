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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

/**
 * Media-type string constants for the hypermedia formats the
 * framework's HATEOAS surface emits.
 *
 * <p>
 * Two formats are first-class citizens. {@link #HAL} is the
 * lowest-common-denominator JSON shape every HAL-aware client
 * understands; {@link #HAL_FORMS} is its strict superset that
 * adds the {@code _templates} block carrying write-affordance
 * metadata (PUT / PATCH / DELETE / bulk variants). The framework
 * registers both and lets Spring MVC's content negotiation pick
 * the response shape from the request's {@code Accept} header.
 * </p>
 *
 * <p>
 * Framework MVC controller interfaces no longer pin a
 * {@code produces = ...} attribute on their {@code @*Mapping}
 * annotations — Spring MVC content negotiation selects the
 * response shape from the request {@code Accept} header against
 * the registered {@code HttpMessageConverter}s. The HATEOAS
 * auto-configuration registers the HAL and HAL-FORMS converters
 * via {@code @EnableHypermediaSupport(type = { HAL, HAL_FORMS })},
 * so a request whose {@code Accept} matches {@link #HAL} or
 * {@link #HAL_FORMS} hits the corresponding converter and a
 * request whose {@code Accept} matches {@code application/json}
 * gets HAL by default (Spring HATEOAS aliases JSON to HAL when
 * {@code spring.hateoas.use-hal-as-default-json-media-type=true}).
 * The constants here are exposed for client-side code (typically
 * test code that asserts the server emits the requested
 * representation by setting an explicit {@code Accept} header).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HateoasMediaTypes {

    /**
     * The HAL JSON media type — {@code application/hal+json}.
     */
    public static final String HAL = "application/hal+json";

    /**
     * The HAL-FORMS JSON media type — {@code application/prs.hal-forms+json}.
     */
    public static final String HAL_FORMS = "application/prs.hal-forms+json";

    private HateoasMediaTypes() {

        // Not instantiable
    }
}
