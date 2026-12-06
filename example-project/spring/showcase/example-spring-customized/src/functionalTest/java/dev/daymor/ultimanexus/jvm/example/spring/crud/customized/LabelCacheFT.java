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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.interceptor.SimpleKey;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving the {@code @Cached} entity
 * on the customized {@code Label} actually populates the Spring
 * cache, that repeat {@code findById} calls short-circuit the
 * database round-trip, and that a write (delete) evicts the
 * by-id region so the next read repopulates from the database.
 *
 * <p>
 * Invokes the generated {@code LabelService} directly so the
 * assertions exercise the cache lifecycle without coupling to
 * the JSON serializer or controller layer. The cache-state
 * inspection is direct ({@code CacheManager#getCache("label").get(id)})
 * and the query-count scanEvent is the strongest empirical proof the
 * second read truly bypassed the database — Hibernate
 * {@code Statistics} is the framework-blessed test harness for
 * Spring-Cache integrations.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import({
    PostgresContainerTestConfig.class, HibernateStatisticsTestConfig.class
})
@ActiveProfiles("test")
class LabelCacheFT {

    /** Cache region name framework-derived from the {@code Label} entity's simple name. */
    private static final String LABEL_REGION = "label";

    /** Cache region name for the no-arg {@code findAll()} cache. */
    private static final String LABEL_ALL_REGION = "label-all";

    /** Sample label label seeded for read-path tests. */
    private static final String PREMIUM_LABEL = "premium";

    /** Sample label label seeded for write-path tests. */
    private static final String ENTERPRISE_LABEL = "enterprise";

    /** Sample label label seeded for the no-arg find-all path. */
    private static final String STARTER_LABEL = "starter";

    /** Expected query count when a request hits the database. */
    private static final long ONE_QUERY = 1L;

    /** Expected query count when a request is served entirely from the cache. */
    private static final long ZERO_QUERIES = 0L;

    /** Generated service exposing the cache-instrumented {@code findById} / {@code save} / {@code deleteById}. */
    @Autowired
    private LabelService labelService;

    /** Entity manager factory used to clean test data + measure query counts. */
    @Autowired
    private EntityManagerFactory emf;

    /** Spring cache manager exposed by the Caffeine cache starter. */
    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from CompanyLabelEntity").executeUpdate();
            em.createQuery("delete from LabelEntity").executeUpdate();
            em.getTransaction().commit();
        }
        cacheManager.getCache(LABEL_REGION).clear();
        cacheManager.getCache(LABEL_ALL_REGION).clear();
    }

    @Test
    void shouldPopulateCacheOnFirstFindByIdAndServeSecondFromCache() {

        final UUID id = saveTag(PREMIUM_LABEL);
        final Cache cache = cacheManager.getCache(LABEL_REGION);
        assertThat(cache).isNotNull();
        cache.clear();

        HibernateStatisticsTestConfig.assertQueryCount(emf, ONE_QUERY, () -> labelService.findById(id));
        assertThat(cache.get(id)).isNotNull();

        HibernateStatisticsTestConfig.assertQueryCount(emf, ZERO_QUERIES, () -> labelService.findById(id));
    }

    @Test
    void shouldServeNoArgFindAllFromCacheOnSecondCall() {

        saveTag(STARTER_LABEL);
        final Cache cache = cacheManager.getCache(LABEL_ALL_REGION);
        assertThat(cache).isNotNull();
        cache.clear();

        HibernateStatisticsTestConfig.assertQueryCount(emf, ONE_QUERY, labelService::findAll);

        HibernateStatisticsTestConfig.assertQueryCount(emf, ZERO_QUERIES, labelService::findAll);
    }

    @Test
    void shouldEvictNoArgFindAllRegionOnSaveSoNextCallRepopulates() {

        saveTag(STARTER_LABEL);
        labelService.findAll();
        final Cache cache = cacheManager.getCache(LABEL_ALL_REGION);
        assertThat(cache).isNotNull();
        assertThat(cache.get(SimpleKey.EMPTY)).isNotNull();

        saveTag(PREMIUM_LABEL);

        assertThat(cache.get(SimpleKey.EMPTY)).isNull();
    }

    @Test
    void shouldEvictCachedEntryOnDeleteSoNextFindByIdRepopulates() {

        final UUID id = saveTag(ENTERPRISE_LABEL);

        labelService.findById(id);
        final Cache cache = cacheManager.getCache(LABEL_REGION);
        assertThat(cache).isNotNull();
        assertThat(cache.get(id)).isNotNull();

        labelService.deleteById(id);

        assertThat(cache.get(id)).isNull();
    }

    private UUID saveTag(final String label) {

        final LabelEntity saved = labelService.save(LabelEntity.builder().label(label).build());
        return saved.getId();
    }
}
