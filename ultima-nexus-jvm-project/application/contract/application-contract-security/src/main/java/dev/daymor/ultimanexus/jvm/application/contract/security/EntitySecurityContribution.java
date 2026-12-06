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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

/**
 * Vendor-neutral SPI carrying the HTTP-route authorisation rules
 * for a single entity, derived from its {@code @Secured}
 * annotation at compile time.
 *
 * <p>
 * One bean per {@code @Secured} entity is emitted by the
 * annotation processor; the runtime {@code SecurityFilterChain}
 * collects every implementation and translates the rules into
 * Spring Security's
 * {@code AuthorizeHttpRequestsConfigurer.requestMatchers(...)}
 * calls — one matcher per HTTP verb mapped to the resolved role
 * list. The result is HTTP-layer authorisation: the security
 * filter chain rejects unauthorised requests before Spring MVC
 * even parses the request body, so a non-{@code ADMIN} POST to a
 * write-protected bulk endpoint receives {@code 403} regardless
 * of body validity.
 * </p>
 *
 * <p>
 * Spring's documented Method-Security alternative
 * ({@code @PreAuthorize} on the controller method) runs at
 * method-invocation time — <em>after</em> argument binding and
 * {@code @Valid} validation. Routing the role-matrix decision
 * through the filter chain instead is therefore both Spring's
 * documented best practice and a strict improvement on response
 * ordering for an unauthorised caller (no validation-surface
 * leakage to anonymous principals).
 * </p>
 *
 * <p>
 * Per-operation custom SpEL ({@code @PreAuth(save = "#this.owns(...)")})
 * remains a method-level decision and is emitted as
 * {@code @PreAuthorize} on the corresponding handler — the two
 * mechanisms compose: URL-based rules apply first at the
 * filter-chain layer, then any per-operation SpEL applies at the
 * method-invocation layer.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class WidgetEntitySecurityContribution implements EntitySecurityContribution {
 *
 *     @Override
 *     public String entityName() {
 *
 *         return "Widget";
 *     }
 *
 *     @Override
 *     public String basePath() {
 *
 *         return "/widgets";
 *     }
 *
 *     @Override
 *     public SecurityContributionRules rules() {
 *
 *         return new SecurityContributionRules(List.of(), List.of("ADMIN"), List.of("ADMIN"), true);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityContributionRules
 * @since  0.9.0
 */
public interface EntitySecurityContribution {

    /**
     * The simple name of the entity this contribution covers.
     * Used for diagnostic logging only; never affects the
     * resolved rules.
     *
     * @return the entity simple name (e.g. {@code "Widget"})
     */
    String entityName();

    /**
     * The HTTP base path of the generated controller (the value
     * of {@code @RequestMapping} on the controller class). The
     * runtime appends {@code /**} when building the URL matchers
     * so every sub-path of the controller is covered uniformly.
     *
     * @return the base path (e.g. {@code "/widgets"})
     */
    String basePath();

    /**
     * The resolved role-matrix rules for this entity, derived at
     * compile time from {@code @Secured}.
     *
     * @return the rules; never {@code null}
     */
    SecurityContributionRules rules();

    /**
     * The roles a write verb ({@code POST}, {@code PUT}, {@code PATCH}) needs on top of the write roles.
     *
     * <p>
     * A route that both writes the entity and reveals something only some readers may see needs a caller who holds a
     * write role <em>and</em> one of these: restoring an earlier revision writes the entity and puts back values read
     * from its trail, so it needs the entity's write roles and the trail's read roles. A role list alone can only say
     * "any of", so the second requirement is carried here and the chain demands both. Empty (the default) adds
     * nothing.
     * </p>
     *
     * {@snippet :
     *
     * @Override
     * public List<String> writeAlsoRequires() {
     *
     *     return List.of("AUDITOR");
     * }
     * }
     *
     * @return the roles one of which a write also needs; empty for none
     */
    default List<String> writeAlsoRequires() {

        return List.of();
    }
}
