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

package dev.daymor.ultimanexus.jvm.test.functional.spring.hateoas;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface for per-relationship HAL links on a
 * {@code @Queryable(hateoas = true)} entity that carries a singular
 * {@code @Relationship} whose generated link surface advertises a
 * {@code _links.<rel>} entry.
 *
 * <p>
 * The generated link builder contributes the relationship link to the
 * single-resource HAL body only when the persisted owner actually
 * references a target; an owner persisted without the relationship
 * omits the rel entirely. This mirrors the RFC-8288 contract that a
 * link is advertised only when it can be dereferenced — and following the
 * advertised href must reach the related resource, which pins the link to
 * the path the related entity is actually served under. It complements
 * {@link FTHateoasLinksTest} (which pins the entity-level {@code self} /
 * {@code edit} / {@code _embedded} shape, not the per-relationship rels
 * whose names and target paths are entity-specific).
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside other FT
 * interfaces — the shared template methods from {@link FTHateoasTestBase}
 * need only be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class EmployeeFT implements FTHateoasRelationshipLinksTest {
 *
 *     @Override
 *     public String seedOwnerWithRelationshipReturningIds() {
 *
 *         return persistEmployeeWithDepartment();
 *     }
 *
 *     // ... other template methods inherited from FTHateoasTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTHateoasLinksTest
 * @since  0.9.0
 */
public interface FTHateoasRelationshipLinksTest extends FTHateoasTestBase {

    /** JSON path for the mandatory {@code self} link href. */
    String JSON_LINKS_SELF_HREF = "$._links.self.href";

    /** JSON path prefix for a named relationship link block. */
    String JSON_LINKS_PREFIX = "$._links.";

    /**
     * Seeds an owner that references a target through the singular
     * relationship and returns the owner id and the expected target
     * href suffix as a {@link RelationshipLinkSeed}.
     *
     * @return the seeded owner id and expected href suffix.
     */
    RelationshipLinkSeed seedOwnerWithRelationship();

    /**
     * Seeds an owner that does not reference any target through the
     * singular relationship and returns its id as a String path
     * segment.
     *
     * @return the seeded owner id as a String.
     */
    String seedOwnerWithoutRelationshipReturningIdPath();

    /**
     * Returns the HAL relation name the link builder advertises for
     * the singular relationship — the relationship field name.
     *
     * @return the relationship rel name.
     */
    String relationshipLinkRel();

    /**
     * Returns the target collection-path fragment the relationship
     * href is expected to contain (e.g. {@code /departments/}).
     *
     * @return the target collection-path fragment.
     */
    String relationshipLinkHrefFragment();

    @Test
    @DisplayName("Single-resource GET advertises _links.<rel> when the relationship is set")
    default void shouldAdvertiseRelationshipLinkWhenRelationshipIsSet() {

        // Arrange
        final RelationshipLinkSeed seed = seedOwnerWithRelationship();

        // Act / Assert
        requestClient().get()
            .uri(singleResourcePath(seed.ownerIdPath()))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_LINKS_SELF_HREF)
            .exists()
            .jsonPath(relationshipLinkHrefPath())
            .value((String href) -> assertThat(href).contains(relationshipLinkHrefFragment())
                .endsWith(seed.targetIdPath()));
    }

    @Test
    @DisplayName("Following _links.<rel> reaches the related resource")
    default void shouldServeRelatedResourceWhenFollowingRelationshipLink() {

        // Arrange
        final RelationshipLinkSeed seed = seedOwnerWithRelationship();
        final AtomicReference<String> advertised = new AtomicReference<>();
        requestClient().get()
            .uri(singleResourcePath(seed.ownerIdPath()))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(relationshipLinkHrefPath())
            .<String>value(advertised::set);

        // Act / Assert
        requestClient().get().uri(advertised.get()).exchange().expectStatus().isOk();
    }

    @Test
    @DisplayName("Single-resource GET omits _links.<rel> when the relationship is null")
    default void shouldOmitRelationshipLinkWhenRelationshipIsNull() {

        // Arrange
        final String idPath = seedOwnerWithoutRelationshipReturningIdPath();

        // Act / Assert
        requestClient().get()
            .uri(singleResourcePath(idPath))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_LINKS_SELF_HREF)
            .exists()
            .jsonPath(JSON_LINKS_PREFIX + relationshipLinkRel())
            .doesNotExist();
    }

    private String singleResourcePath(final String idPath) {

        return getBasePath() + "/" + idPath;
    }

    private String relationshipLinkHrefPath() {

        return JSON_LINKS_PREFIX + relationshipLinkRel() + ".href";
    }

    /**
     * Carries the seeded owner id and the expected target href suffix
     * for the relationship-set assertion.
     *
     * @param  ownerIdPath  the seeded owner id as a String path segment.
     * @param  targetIdPath the seeded target id the relationship href is
     *                      expected to end with.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    record RelationshipLinkSeed(String ownerIdPath, String targetIdPath) {}
}
