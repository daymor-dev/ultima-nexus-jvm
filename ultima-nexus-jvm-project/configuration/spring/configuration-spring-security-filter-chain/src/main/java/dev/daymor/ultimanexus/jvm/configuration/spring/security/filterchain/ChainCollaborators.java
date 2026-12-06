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

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;

/**
 * What the framework's filter chain is assembled from, beyond the builder and
 * the bound properties.
 *
 * <p>
 * Grouped into one type because the two chains — servlet and reactive — need
 * the same set, and passing them individually put both bean methods at the
 * parameter ceiling: the reactive one crossed it the moment the cross-origin
 * source was added, which is a signal that the list had become a thing in its
 * own right rather than an incidental set of arguments. Adding the next
 * collaborator now changes one record instead of two signatures.
 * </p>
 *
 * {@snippet :
 *
 * // Registered as a bean, because a record is not something Spring autowires:
 * ChainCollaborators<HttpSecurityCustomizer> collaborators = new ChainCollaborators<>(entityContributions,
 *     publicEndpoints, roleGates, customizers, interactiveLogin, exemptions);
 * }
 *
 * @param  entityContributions the per-entity route authorisation contributions
 *                             collected at startup.
 * @param  publicEndpoints     the routes contributed as reachable without
 *                             authentication.
 * @param  roleGates           the role requirements contributed for
 *                             hand-written routes; they only add to what the
 *                             other rules decide.
 * @param  customizers         extra customizer beans applied before the chain
 *                             is built.
 * @param  interactiveLogin    the declaration, when present, that something on
 *                             the chain performs a browser-redirect sign-in —
 *                             which needs a session to correlate its round
 *                             trip and a redirect rather than a {@code 401}.
 * @param  csrfExemptions      the routes declared to carry their own proof
 *                             rather than ride on the session, and so not
 *                             asked for the anti-forgery token.
 * @param  <C>                 the stack's customizer type: the servlet and
 *                             reactive builders are unrelated types, so each
 *                             chain binds its own.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record ChainCollaborators<C>(
    List<EntitySecurityContribution> entityContributions, List<PublicEndpointContribution> publicEndpoints,
    List<RoleGatedEndpointContribution> roleGates, ObjectProvider<C> customizers,
    ObjectProvider<InteractiveLoginRequirement> interactiveLogin, List<CsrfExemption> csrfExemptions) {

    /**
     * Compact constructor defensively copying the contributed lists.
     *
     * <p>
     * The lists arrive from the bean factory and are read while the chain is
     * assembled; copying them keeps the assembled chain from depending on a
     * collection anything else could still mutate.
     * </p>
     */
    public ChainCollaborators {

        entityContributions = List.copyOf(entityContributions);
        publicEndpoints = List.copyOf(publicEndpoints);
        roleGates = List.copyOf(roleGates);
        csrfExemptions = List.copyOf(csrfExemptions);
    }

    /**
     * Returns the customizer beans in the order they must be applied.
     *
     * @return the ordered customizers, never {@code null}.
     */
    public List<C> orderedCustomizers() {

        return customizers.orderedStream().toList();
    }

    /**
     * The route patterns exempted from the anti-forgery check, in declaration
     * order.
     *
     * {@snippet :
     *
     * String[] exempted = collaborators.csrfExemptPatterns(); // ["/auth/federated/token"]
     * }
     *
     * @return the patterns.
     */
    public String[] csrfExemptPatterns() {

        return CsrfProtection.exemptPatterns(csrfExemptions);
    }

    /**
     * Returns the interactive-login declaration, or {@code null} when nothing
     * on the chain performs a browser-redirect sign-in.
     *
     * @return the declaration, or {@code null}.
     */
    @Nullable
    public InteractiveLoginRequirement interactiveLoginOrNull() {

        return interactiveLogin.getIfAvailable();
    }
}
