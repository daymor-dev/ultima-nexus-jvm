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

package dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LinkBagTest {

    /** IANA "self" relation, used to assert insertion-order and dedup behaviour. */
    private static final String SELF = "self";

    /** IANA "next" relation, paired with {@link #SELF} in the multi-entry assertions. */
    private static final String NEXT = "next";

    /** Sample {@code self} URL used across the test cases. */
    private static final String SELF_HREF = "https://example.test/companies/1";

    /** Sample {@code next} URL used across the test cases. */
    private static final String NEXT_HREF = "https://example.test/companies?page=1";

    @Test
    void shouldReturnSharedEmptyInstanceWhenNoEntriesAdded() {

        final LinkBag empty1 = LinkBag.empty();
        final LinkBag empty2 = LinkBag.builder().build();

        assertThat(empty1).isSameAs(empty2);
        assertThat(empty1.isEmpty()).isTrue();
        assertThat(empty1.entries()).isEmpty();
    }

    @Test
    void shouldPreserveInsertionOrderWhenMultipleRelationsAdded() {

        final LinkBag bag = LinkBag.builder().add(SELF, SELF_HREF).add(NEXT, NEXT_HREF).build();

        assertThat(bag.entries()).extracting(LinkBag.LinkEntry::relation).containsExactly(SELF, NEXT);
    }

    @Test
    void shouldDeduplicateByRelationKeepingLastWriteWhenSameRelationAddedTwice() {

        final String overwrittenHref = "https://example.test/companies/2";

        final LinkBag bag = LinkBag.builder().add(SELF, SELF_HREF).add(SELF, overwrittenHref).build();

        assertThat(bag.entries()).hasSize(1);
        assertThat(bag.entries().get(0).href()).isEqualTo(overwrittenHref);
    }

    @Test
    void shouldThrowExceptionWhenRelationIsBlank() {

        assertThatThrownBy(() -> new LinkBag.LinkEntry("  ", SELF_HREF)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("relation");
    }

    @Test
    void shouldThrowExceptionWhenHrefIsBlank() {

        assertThatThrownBy(() -> new LinkBag.LinkEntry(SELF, "")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("href");
    }

    @Test
    void shouldExposeImmutableEntriesListWhenCallerAttemptsMutation() {

        final LinkBag bag = LinkBag.builder().add(SELF, SELF_HREF).build();

        assertThatThrownBy(() -> bag.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
