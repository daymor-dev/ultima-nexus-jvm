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

package dev.daymor.ultimanexus.jvm.test.functional.spring.jpa;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * The functional-test base of a JPA entity: the {@link EntityManagerFactory} the suite empties the database through,
 * and the {@link #cleanDatabase()} that does it with Hibernate's {@link org.hibernate.relational.SchemaManager}.
 *
 * <p>
 * It lives apart from {@link FTTestBase} so the base, and with it every generated functional test of a Spring Data
 * JDBC, jOOQ or R2DBC entity, names no JPA type and starts in an application with no JPA on its classpath.
 * </p>
 *
 * {@snippet :
 *
 * class CompanyFT implements FTJpaTestBase, FTFindByIdTest {
 *
 *     @Autowired
 *     private EntityManagerFactory emf;
 *
 *     @Override
 *     public EntityManagerFactory getEntityManagerFactory() {
 *
 *         return emf;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface FTJpaTestBase extends FTTestBase {

    /**
     * Returns the {@link EntityManagerFactory} the database is emptied through, and a statement count is asserted
     * against.
     *
     * @return the entity manager factory.
     */
    EntityManagerFactory getEntityManagerFactory();

    /**
     * Truncates all mapped database tables, resetting the database to an empty state.
     *
     * <p>
     * Uses Hibernate's {@link org.hibernate.relational.SchemaManager#truncateMappedObjects()}, which discovers every
     * mapped table and truncates them without recreating the schema.
     * </p>
     */
    @Override
    default void cleanDatabase() {

        getEntityManagerFactory().unwrap(SessionFactory.class).getSchemaManager().truncateMappedObjects();
    }
}
