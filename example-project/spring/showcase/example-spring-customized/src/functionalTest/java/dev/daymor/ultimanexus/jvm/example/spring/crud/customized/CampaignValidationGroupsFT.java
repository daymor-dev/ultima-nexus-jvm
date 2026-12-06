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

import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @GenerateDto(validationGroups = ..., createGroups = ...,
 * replaceGroups = ...)} end to end: the generated create and replace endpoints
 * validate the {@link Campaign} body against exactly the groups listed for
 * their operation.
 *
 * <p>
 * {@link Campaign} lists {@code Default} and {@link DraftChecks} for every
 * write, {@link NewCampaignChecks} for create only, {@link RevisionChecks} for
 * replace only, and leaves {@link LaunchChecks} out. A body breaking a rule of
 * a group listed for its operation answers {@code 400} naming the field and
 * changes nothing; a body breaking only a rule of a group not listed for its
 * operation is accepted and stored. Each per-operation rule is asserted on both
 * operations, so a group applied to both, or to neither, fails a test; and
 * each test asserts the stored state as well as the status, so validation that
 * refused everything, or validated every group, would fail too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class CampaignValidationGroupsFT {

    /** The name prefix every campaign this test creates carries, so the cleanup removes only its own. */
    private static final String PREFIX = "Grouped-";

    /** The named parameter carrying a campaign name. */
    private static final String NAME = "name";

    /** Request-body key for the budget. */
    private static final String BUDGET = "budget";

    /** Request-body key for the landing page. */
    private static final String LANDING_PAGE = "landingPage";

    /** Request-body key for the revision note. */
    private static final String REVISION_NOTE = "revisionNote";

    /** A revision note the replacement rules accept. */
    private static final String NOTE = "Moved to the summer catalogue";

    /** A budget the draft rules accept. */
    private static final double VALID_BUDGET = 2500.0;

    /** A budget the draft rules refuse. */
    private static final double NEGATIVE_BUDGET = -1.0;

    /** A budget the draft rules accept and the new-campaign rules refuse. */
    private static final double ZERO_BUDGET = 0.0;

    /** A second valid budget, telling a refused replacement apart from a stored one. */
    private static final double RAISED_BUDGET = 3000.0;

    /** A landing page the launch rules accept. */
    private static final String LANDING_URL = "https://example.com/spring-sale";

    /** A landing page the launch rules would refuse, were they enforced. */
    private static final String BLANK = " ";

    /** The campaign collection. */
    private static final String CAMPAIGNS = "/api/campaigns";

    /** A single campaign. */
    private static final String CAMPAIGN = CAMPAIGNS + "/{id}";

    /** The field named by the first rejection in the problem detail. */
    private static final String FIRST_REJECTED_FIELD = "$.errors[0].field";

    /** Counts the campaigns carrying the given name. */
    private static final String COUNT_NAMED = "select count(c) from CampaignEntity c where c.name = :name";

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed, inspect and clean. */
    @Autowired
    private EntityManagerFactory emf;

    @AfterEach
    void tearDown() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from CampaignEntity c where c.name like :prefix")
                .setParameter("prefix", PREFIX + "%")
                .executeUpdate();
            em.getTransaction().commit();
        }
    }

    @Test
    void shouldRefuseCreateWhenBudgetBreaksDraftChecks() {

        final String name = uniqueName();

        post(Map.of(NAME, name, BUDGET, NEGATIVE_BUDGET, LANDING_PAGE, LANDING_URL)).expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath(FIRST_REJECTED_FIELD)
            .isEqualTo(BUDGET);

        assertThat(countNamed(name)).isZero();
    }

    @Test
    void shouldRefuseCreateWhenNameBreaksDefaultGroup() {

        post(Map.of(NAME, BLANK, BUDGET, VALID_BUDGET, LANDING_PAGE, LANDING_URL)).expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath(FIRST_REJECTED_FIELD)
            .isEqualTo(NAME);
    }

    @Test
    void shouldCreateWithoutLandingPageBecauseLaunchChecksAreNotListed() {

        final String name = uniqueName();

        post(Map.of(NAME, name, BUDGET, VALID_BUDGET, LANDING_PAGE, BLANK)).expectStatus()
            .isEqualTo(HttpStatus.CREATED);

        assertThat(countNamed(name)).isEqualTo(1L);
    }

    @Test
    void shouldRefuseReplaceWhenBudgetBreaksDraftChecks() {

        final String name = uniqueName();
        final UUID id = persist(name);

        put(id, Map.of(NAME, name, BUDGET, NEGATIVE_BUDGET, LANDING_PAGE, LANDING_URL, REVISION_NOTE, NOTE))
            .expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath(FIRST_REJECTED_FIELD)
            .isEqualTo(BUDGET);

        assertThat(stored(id).getBudget()).isEqualTo(VALID_BUDGET);
    }

    @Test
    void shouldReplaceWithBlankLandingPageBecauseLaunchChecksAreNotListed() {

        final String name = uniqueName();
        final UUID id = persist(name);

        put(id, Map.of(NAME, name, BUDGET, VALID_BUDGET, LANDING_PAGE, BLANK, REVISION_NOTE, NOTE)).expectStatus()
            .isOk();

        assertThat(stored(id).getLandingPage()).isEqualTo(BLANK);
    }

    @Test
    void shouldRefuseCreateWhenBudgetIsZeroBecauseNewCampaignChecksApplyOnCreate() {

        final String name = uniqueName();

        post(Map.of(NAME, name, BUDGET, ZERO_BUDGET, LANDING_PAGE, LANDING_URL)).expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath(FIRST_REJECTED_FIELD)
            .isEqualTo(BUDGET);

        assertThat(countNamed(name)).isZero();
    }

    @Test
    void shouldReplaceWithZeroBudgetBecauseNewCampaignChecksDoNotApplyOnReplace() {

        final String name = uniqueName();
        final UUID id = persist(name);

        put(id, Map.of(NAME, name, BUDGET, ZERO_BUDGET, LANDING_PAGE, LANDING_URL, REVISION_NOTE, NOTE)).expectStatus()
            .isOk();

        assertThat(stored(id).getBudget()).isEqualTo(ZERO_BUDGET);
    }

    @Test
    void shouldRefuseReplaceWithoutRevisionNoteBecauseRevisionChecksApplyOnReplace() {

        final String name = uniqueName();
        final UUID id = persist(name);

        put(id, Map.of(NAME, name, BUDGET, RAISED_BUDGET, LANDING_PAGE, LANDING_URL)).expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST)
            .expectBody()
            .jsonPath(FIRST_REJECTED_FIELD)
            .isEqualTo(REVISION_NOTE);

        assertThat(stored(id).getBudget()).isEqualTo(VALID_BUDGET);
    }

    @Test
    void shouldCreateWithoutRevisionNoteBecauseRevisionChecksDoNotApplyOnCreate() {

        final String name = uniqueName();

        post(Map.of(NAME, name, BUDGET, VALID_BUDGET, LANDING_PAGE, LANDING_URL)).expectStatus()
            .isEqualTo(HttpStatus.CREATED);

        assertThat(countNamed(name)).isEqualTo(1L);
        assertThat(storedNamed(name).getRevisionNote()).isNull();
    }

    private RestTestClient.ResponseSpec post(final Map<String, Object> body) {

        return client.post().uri(CAMPAIGNS).contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private RestTestClient.ResponseSpec put(final UUID id, final Map<String, Object> body) {

        return client.put().uri(CAMPAIGN, id).contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }

    private static String uniqueName() {

        return PREFIX + UUID.randomUUID();
    }

    private long countNamed(final String name) {

        try (EntityManager em = emf.createEntityManager()) {

            return em.createQuery(COUNT_NAMED, Long.class).setParameter(NAME, name).getSingleResult();
        }
    }

    private CampaignEntity storedNamed(final String name) {

        try (EntityManager em = emf.createEntityManager()) {

            return em.createQuery("select c from CampaignEntity c where c.name = :name", CampaignEntity.class)
                .setParameter(NAME, name)
                .getSingleResult();
        }
    }

    private CampaignEntity stored(final UUID id) {

        try (EntityManager em = emf.createEntityManager()) {

            return em.find(CampaignEntity.class, id);
        }
    }

    private UUID persist(final String name) {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            final CampaignEntity campaign
                = CampaignEntity.builder().name(name).budget(VALID_BUDGET).landingPage(LANDING_URL).build();
            em.persist(campaign);
            em.getTransaction().commit();
            return campaign.getId();
        }
    }
}
