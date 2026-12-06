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

import java.util.Objects;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Resolves the {@code scheme://host[:port]/contextPath} prefix
 * the framework's HATEOAS link builders prepend to every link
 * they emit.
 *
 * <p>
 * The resolver is stateless and exposes a single
 * {@link #currentRequestUrlPrefix()} method that derives the
 * prefix from Spring MVC's current request attributes. The
 * generated controller calls it <strong>once</strong> at the top
 * of each handler, stores the resulting string in a local
 * variable, and hands it to every link the response needs. This
 * shape — one resolver call per request, the prefix passed by
 * value into the per-entity link builder — is the basis of the
 * framework's link-emission performance: the proxy-and-reflection
 * cost {@code WebMvcLinkBuilder.linkTo(methodOn(...))} pays on
 * every link is replaced with simple string concatenation.
 * </p>
 *
 * <p>
 * The resolver requires an active Spring MVC request — it must
 * be invoked from within a controller-handled request thread,
 * not from a background scheduler or message listener. Calling
 * it outside an active request raises an
 * {@link IllegalStateException} with a diagnostic message; the
 * generated controllers never reach this branch because they
 * always run inside the MVC dispatch.
 * </p>
 *
 * <p>
 * The bean is intentionally a singleton, not request-scoped:
 * request scoping requires a CGLIB proxy and dispatches every
 * call through it, which costs more than the
 * {@link RequestContextHolder} thread-local lookup the resolver
 * already does. Callers that need to amortise the lookup cache
 * the returned string locally, which is the canonical pattern
 * the generated code follows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class HateoasLinkContextResolver {

    /**
     * The prefix the REST API is mounted under (for example {@code /api}),
     * appended to the resolved request prefix so emitted links target the live
     * route; empty when the API is mounted at the root.
     */
    private final String apiPrefix;

    /**
     * Creates a resolver that appends the given API prefix to every emitted URL.
     *
     * @param apiPrefix the prefix the REST API mounts under
     *                  ({@code ultima-nexus.web.api-prefix}, default {@code /api});
     *                  pass the empty string when the API is mounted at the root
     */
    public HateoasLinkContextResolver(final String apiPrefix) {

        this.apiPrefix = apiPrefix;
    }

    /**
     * Returns the absolute URL prefix
     * ({@code scheme://host[:port]/contextPath/apiPrefix}) for the
     * current Spring MVC request.
     *
     * <p>
     * The returned string carries no trailing slash so callers
     * concatenate path segments without worrying about double
     * slashes. The prefix accounts for any servlet container
     * context-path and for forwarded headers Spring MVC's
     * {@code ForwardedHeaderFilter} surfaces, so applications running
     * behind a reverse proxy still emit client-correct URLs, and it
     * appends the configured API prefix (for example {@code /api})
     * so links target the mounted REST route rather than the bare
     * request root.
     * </p>
     *
     * @return                       The absolute URL prefix; never
     *                               {@code null}, never empty.
     * @throws IllegalStateException If the resolver is invoked
     *                               outside a Spring MVC
     *                               request thread (the
     *                               {@link RequestContextHolder}
     *                               is empty).
     */
    public String currentRequestUrlPrefix() {

        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes)) {

            throw new IllegalStateException("HateoasLinkContextResolver invoked outside a Spring MVC request thread. "
                + "The resolver depends on RequestContextHolder; call it from a controller handler, "
                + "not from a background scheduler or message listener.");
        }
        final String prefix = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        Objects.requireNonNull(prefix, "ServletUriComponentsBuilder returned a null URL prefix");
        return prefix + apiPrefix;
    }
}
