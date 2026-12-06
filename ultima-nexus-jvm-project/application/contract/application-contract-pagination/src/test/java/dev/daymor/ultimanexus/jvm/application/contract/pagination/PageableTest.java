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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link Pageable} contract default overloads.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PageableTest {

    @Test
    void shouldRouteNoArgFindAllThroughDefaultCappedPageRequestWithEmptyFetchPlan() {

        final UUID row = UUID.randomUUID();
        final AtomicReference<FindAllQuery<UUID>> captured = new AtomicReference<>();
        final Pageable<UUID, UUID> pageable = query -> {

            captured.set(query);
            return OffsetPage.of(List.of(row), query.request());
        };

        final List<UUID> actual = pageable.findAll();

        assertThat(actual).containsExactly(row);
        final FindAllQuery<UUID> query = captured.get();
        assertThat(query.request().page()).isEqualTo(PageRequest.FIRST_PAGE);
        assertThat(query.request().size()).isEqualTo(ListReadable.DEFAULT_PAGE_CAP);
        assertThat(query.request().requestTotal()).isFalse();
        assertThat(query.order().isUnsorted()).isTrue();
        assertThat(query.fetchPlan().isEmpty()).isTrue();
    }
}
