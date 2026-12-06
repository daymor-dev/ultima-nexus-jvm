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

package dev.daymor.ultimanexus.jvm.test.application.port.input.readable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Vendor-neutral base interface for read-side input-port contract
 * tests.
 *
 * <p>
 * Centralises the template-method fixtures every read-side
 * {@code Contract} interface needs: an identifier that does
 * resolve to a persisted entity, an identifier that does not, and
 * the model the existing identifier is expected to resolve to.
 * Concrete test classes implement these once and the implementing
 * class can compose {@code InputPortFindByIdContract} and
 * {@code InputPortExistsByIdContract} without redeclaring the
 * fixtures.
 * </p>
 *
 * <p>
 * This base is deliberately framework-free: it does not depend on
 * Spring, JPA, or any container, so the same contract can be
 * driven by a plain in-memory fake, a Testcontainers-backed
 * integration harness, or a Spring slice test.
 * </p>
 *
 * {@snippet :
 * class MyServiceContractTest
 *     implements InputPortFindByIdContract<Long, Company>, InputPortExistsByIdContract<Long, Company> {
 *
 *     private final MyService service = new MyService(new InMemoryRepo());
 *
 *     @Override
 *     public InputPortFindById<Long, Company> portUnderTestFindById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public InputPortExistsById<Long> portUnderTestExistsById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Long existingId() {
 *
 *         return service.save(Company.builder().name("Acme").build()).getId();
 *     }
 *
 *     @Override
 *     public Long nonExistentId() {
 *
 *         return -1L;
 *     }
 *
 *     @Override
 *     public Company expectedModelForExistingId() {
 *
 *         return service.findById(existingId());
 *     }
 * }
 * }
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             read-side port under test.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortReadableTestBase<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the identifier of an entity known to be present in
     * the test data so the read-side contract can exercise the
     * happy path.
     *
     * @return The identifier of an existing persisted entity;
     *         never {@code null}.
     */
    I existingId();

    /**
     * Returns an identifier that resolves to no persisted entity
     * so the read-side contract can exercise the not-found path.
     *
     * @return An identifier that maps to no row; never
     *         {@code null}.
     */
    I nonExistentId();

    /**
     * Returns the model the contract expects
     * {@link dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindById#findById(Comparable)
     * findById(existingId())} to yield, so the contract can assert
     * the port returns the right shape — not just any non-null
     * value.
     *
     * @return The model expected to be returned for
     *         {@link #existingId()}; never {@code null}.
     */
    M expectedModelForExistingId();
}
