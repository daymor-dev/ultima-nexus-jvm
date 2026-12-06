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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link R2dbcRelationships}: a to-one path becomes the foreign key of the related rows, nothing
 * matching becomes a criterion no row satisfies, a request reaching through no relationship is left alone, and a
 * lookup matching more than the bound fails the stream.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class R2dbcRelationshipsTest {

    /** A path reaching through the to-one relationship. */
    private static final String ALBUM_TITLE = "album.title";

    /** A property of the related row. */
    private static final String TITLE = "title";

    /** The to-one relationship. */
    private static final String ALBUM = "album";

    /** A leaf value of the related row. */
    private static final String BLUE = "Blue";

    /** The client the owner statements would run through; never reached by a to-one path. */
    @Mock
    private DatabaseClient client;

    @Test
    void shouldResolveToOnePathToTheForeignKeyOfTheRelatedRows() {

        final UUID album = UUID.randomUUID();
        final AtomicReference<FilterRequest> asked = new AtomicReference<>();
        final R2dbcRelationships relationships = relationships((filter, limit) -> {

            asked.set(filter);
            return Mono.just(List.of(album));
        });

        final FilterRequest resolved
            = relationships.resolve(FilterRequest.of(FilterCriterion.of(ALBUM_TITLE, Operator.EQ, BLUE)), client)
                .block();

        assertThat(resolved).isNotNull();
        assertThat(resolved.criteria()).containsExactly(FilterCriterion.in("album.id", Operator.IN, List.of(album)));
        assertThat(asked.get()).isEqualTo(FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, BLUE)));
    }

    @Test
    void shouldResolvePathMatchingNothingToCriterionNoRowSatisfies() {

        final R2dbcRelationships relationships = relationships((filter, limit) -> Mono.just(List.of()));

        final FilterRequest resolved
            = relationships.resolve(FilterRequest.of(FilterCriterion.of(ALBUM_TITLE, Operator.EQ, BLUE)), client)
                .block();

        assertThat(resolved).isNotNull();
        assertThat(resolved.criteria()).containsExactly(FilterCriterion.of("id", Operator.IS_NULL));
    }

    @Test
    void shouldLeaveRequestReachingThroughNoRelationshipAlone() {

        final FilterRequest request = FilterRequest.of(FilterCriterion.of(TITLE, Operator.EQ, BLUE));

        final FilterRequest resolved = R2dbcRelationships.none().resolve(request, client).block();

        assertThat(resolved).isSameAs(request);
    }

    @Test
    void shouldFailTheStreamWhenTheLookupMatchesMoreThanTheBound() {

        final List<Object> tooMany = new ArrayList<>();

        for (int index = 0; index <= RelationshipFilters.MAX_ROWS; index++) {

            tooMany.add(index);
        }
        final R2dbcRelationships relationships = relationships((filter, limit) -> Mono.just(tooMany));
        final FilterRequest request = FilterRequest.of(FilterCriterion.of(ALBUM_TITLE, Operator.LIKE, "%"));

        assertThatThrownBy(() -> relationships.resolve(request, client).block())
            .isInstanceOf(InvalidInputException.class);
    }

    private static R2dbcRelationships relationships(final R2dbcRelationships.RelatedRows albums) {

        return R2dbcRelationships.of(RelationshipFilters.builder().toOne(ALBUM).build(), Map.of(ALBUM, albums));
    }
}
