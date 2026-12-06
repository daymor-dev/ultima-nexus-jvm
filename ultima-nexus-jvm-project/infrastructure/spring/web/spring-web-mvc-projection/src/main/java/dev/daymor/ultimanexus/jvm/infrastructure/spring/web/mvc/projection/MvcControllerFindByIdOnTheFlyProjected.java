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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.io.Serializable;
import java.util.Map;
import java.util.Optional;

import jakarta.persistence.EntityManager;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import dev.daymor.ultimanexus.jvm.application.contract.projection.ProjectionLeafRegistry;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection.OnTheFlyProjectionResolver;

/**
 * Spring MVC controller interface that adds a
 * {@code GET /{id}?fields=...} handler returning an ad-hoc
 * projected single row, sibling to {@code findById} on the same
 * path.
 *
 * <p>
 * The default method is annotated
 * {@code @GetMapping(value = "/{id}", params = "fields")} so
 * Spring MVC routes requests carrying a {@code ?fields=} query
 * parameter to this handler and routes the unparameterised case
 * to the regular {@code
 * dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerFindById
 * MvcControllerFindById#findById(Comparable)} handler — the same
 * URL serves either the full entity or a projected map row
 * depending on whether {@code ?fields=} is present.
 * </p>
 *
 * <p>
 * The handler resolves the request fields against
 * {@link ProjectionLeafRegistry#resolveAll(java.util.List)} via
 * the inherited {@link MvcControllerOnTheFlyProjectedSupport#resolveFields}
 * helper (a {@code null} registry triggers a 400 saying the entity
 * is not {@code @Queryable}; an unknown name triggers a 400 listing
 * every offender) and dispatches to {@link
 * OnTheFlyProjectionResolver#findById(EntityManager, Class, Map,
 * Comparable, org.springframework.data.jpa.domain.Specification)} with the
 * controller's {@link MvcControllerOnTheFlyProjectedSupport#getOnTheFlyRowScope()
 * row scope}; an empty {@link Optional} maps to a 404 via
 * {@link NotFoundException}, which a row outside the scope is reported as too.
 * </p>
 *
 * <p>
 * Generated controllers add this interface as a superinterface
 * automatically when their entity declares {@code @Queryable};
 * hand-written controllers may also implement it. The required
 * getters are inherited from
 * {@link MvcControllerOnTheFlyProjectedSupport} and are wired
 * through constructor injection in the generated controller.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanyController implements MvcControllerFindByIdOnTheFlyProjected<UUID, CompanyEntity> {
 *
 *     private final OnTheFlyProjectionResolver onTheFlyProjectionResolver;
 *
 *     private final ProjectionLeafRegistries projectionLeafRegistries;
 *
 *     private final EntityManager entityManager;
 *
 *     @Override
 *     public OnTheFlyProjectionResolver getOnTheFlyProjectionResolver() {
 *
 *         return onTheFlyProjectionResolver;
 *     }
 *
 *     @Override
 *     public ProjectionLeafRegistries getProjectionLeafRegistries() {
 *
 *         return projectionLeafRegistries;
 *     }
 *
 *     @Override
 *     public EntityManager getOnTheFlyProjectedEntityManager() {
 *
 *         return entityManager;
 *     }
 *
 *     @Override
 *     public Class<CompanyEntity> getOnTheFlyProjectedModelClass() {
 *
 *         return CompanyEntity.class;
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID type of the entity.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     ad-hoc projection views.
 * @author             Malcolm Rozé
 * @see                MvcControllerOnTheFlyProjectedSupport
 * @see                OnTheFlyProjectionResolver
 * @see                FieldsParam
 * @since              0.9.0
 */
public interface MvcControllerFindByIdOnTheFlyProjected<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>> extends MvcControllerOnTheFlyProjectedSupport<I_ADAPTED, M> {

    /**
     * Loads an ad-hoc projected single row for the entity with the
     * given identifier and the request-supplied {@link FieldsParam}.
     *
     * @param  id     The path-bound adapted identifier of the
     *                entity to project.
     * @param  fields The parsed {@code ?fields=} parameter; never
     *                {@code null} but {@link FieldsParam#present()}
     *                is always {@code true} here because Spring MVC
     *                only routes to this handler when the request
     *                carried {@code ?fields=}.
     * @return        A {@link ResponseEntity} carrying the
     *                projected row as a {@link Map}.
     */
    @GetMapping(value = "/{id}", params = "fields")
    default
        ResponseEntity<?> findByIdOnTheFlyProjected(@PathVariable("id") final I_ADAPTED id, final FieldsParam fields) {

        final Map<String, ProjectionLeafRegistry.Registration> resolved = resolveFields(fields);
        final Class<M> modelClass = getOnTheFlyProjectedModelClass();
        final Optional<Map<String, Object>> row = getOnTheFlyProjectionResolver()
            .findById(getOnTheFlyProjectedEntityManager(), modelClass, resolved, id, getOnTheFlyRowScope());
        return ResponseEntity.ok(row.orElseThrow(() -> new NotFoundException(modelClass, id)));
    }
}
