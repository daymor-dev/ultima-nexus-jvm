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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionColumn;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveProjectionStackGenerator}: the repository of a projection of an owned entity composes
 * the owner scope into every read, and the controller resolves the scope from the request.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveProjectionStackGeneratorTest {

    /** The generated repository's file name. */
    private static final String REPOSITORY = "AccountSummaryRepository";

    /** The generated controller's file name. */
    private static final String CONTROLLER = "AccountSummaryController";

    /** The by-id lookup of an entity that is not owned. */
    private static final String PLAIN_LOOKUP = "reader.findOne(Criteria.where(\"id\").is(id))";

    /** The owner criteria the entity's own persistence adapter composes. */
    private static final String SCOPED_CALL
        = "ownership.scoped(\"Account\", \"" + R2dbcAdapterFixtures.OWNER_PROPERTY + "\", \"\", scope)";

    @Test
    void shouldComposeTheOwnerScopeIntoTheByIdLookupOfAnOwnedEntity() {

        final String code = render(R2dbcAdapterFixtures.ownedMetadata(), false, REPOSITORY);

        assertThat(code).as("the lookup is confined to the caller's rows")
            .contains("reader.findOne(Criteria.where(\"id\").is(id).and(" + SCOPED_CALL + "))")
            .doesNotContain(PLAIN_LOOKUP);
    }

    @Test
    void shouldComposeTheOwnerScopeIntoThePageAndFilterOfAnOwnedEntity() {

        final String code = render(R2dbcAdapterFixtures.ownedMetadata(), true, REPOSITORY);

        assertThat(code).as("the filter narrows the scope and can never widen it")
            .contains("reader.findPage(ownership.narrow(\"Account\", \""
                + R2dbcAdapterFixtures.OWNER_PROPERTY
                + "\", \"\", scope, RelationalCriteriaFactory.toCriteria(filter)), query)");
        assertThat(code).as("the unfiltered page is scoped as well")
            .contains("reader.findPage(" + SCOPED_CALL + ", query)");
        assertThat(code).doesNotContain("findPage(Criteria.empty()");
    }

    @Test
    void shouldInjectTheOwnershipResolverWhenTheEntityIsOwned() {

        final String code = render(R2dbcAdapterFixtures.ownedMetadata(), false, REPOSITORY);

        assertThat(code).contains("R2dbcOwnershipResolver ownership").contains("this.ownership = ownership");
    }

    @Test
    void shouldReadWithoutScopeWhenEntityIsNotOwned() {

        final String code = render(R2dbcAdapterFixtures.plainMetadata(), true, REPOSITORY);

        assertThat(code).contains(PLAIN_LOOKUP)
            .contains("reader.findPage(RelationalCriteriaFactory.toCriteria(filter), query)")
            .doesNotContain("R2dbcOwnershipResolver");
    }

    @Test
    void shouldKeepTheSoftDeleteVisibilityAsTheReadersStandingFilter() {

        final String code = render(R2dbcAdapterFixtures.ownedSoftDeletedMetadata(), false, REPOSITORY);

        assertThat(code).contains("AccountEntity.class, AccountSummary.class, R2dbcSoftDelete.visible()");
    }

    @Test
    void shouldSelectNoStandingFilterWhenTheEntityIsNotSoftDeleted() {

        final String code = render(R2dbcAdapterFixtures.plainMetadata(), false, REPOSITORY);

        assertThat(code).contains("AccountEntity.class, AccountSummary.class, Criteria.empty()");
    }

    @Test
    void shouldResolveTheScopeInTheControllerOfAnOwnedEntity() {

        final String code = render(R2dbcAdapterFixtures.ownedMetadata(), true, CONTROLLER);

        assertThat(code).as("the scope is resolved from the request before the call crosses a Flow port")
            .contains("implements ReactiveOwnedController")
            .contains("ReactiveScopeResolver ownershipScopeResolver")
            .contains(
                "ReactiveControllerFindAllFilteredProjected.super.findAllProjected(filter.toFilterRequest(), query)");
    }

    @Test
    void shouldMapTheProjectionPathsOnTheController() {

        final String code = render(R2dbcAdapterFixtures.plainMetadata(), false, CONTROLLER);

        assertThat(code).contains("@GetMapping(\"/{id}/summary\")")
            .contains("@GetMapping(\"/summaries\")")
            .doesNotContain("ReactiveOwnedController");
    }

    private static String render(final EntityMetadata metadata, final boolean filtered, final String fileName) {

        final ProjectionDescriptor descriptor = new ProjectionDescriptor(
            ClassName.get(R2dbcAdapterFixtures.PACKAGE_NAME, "AccountSummary"), "summaries", "summary",
            List.of(new ProjectionColumn("id", "c.id"), new ProjectionColumn("reference", "c.reference")), Set.of());
        final List<JavaFile> files
            = new ReactiveProjectionStackGenerator(metadata, descriptor, R2dbcAdapterFixtures.PROCESSOR_NAME, filtered)
                .generate();

        return files.stream()
            .filter(file -> fileName.equals(file.typeSpec.name))
            .map(JavaFile::toString)
            .findFirst()
            .orElseThrow();
    }
}
