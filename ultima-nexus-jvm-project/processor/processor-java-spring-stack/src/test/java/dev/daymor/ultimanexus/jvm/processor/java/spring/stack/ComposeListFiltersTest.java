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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FieldLink;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacet;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the filters a generated Compose list offers.
 *
 * <p>
 * An online list must send the selection to the server — filtering the rows it already holds would narrow one page
 * and call it the result — while an offline list must match the rows the device holds, since that is all it reads.
 * Each case asserts where the selection goes, and that the screen offers the control at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeListFiltersTest {

    /** The fixture entity's package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The fixture entity's REST path. */
    private static final String PATH = "/tickets";

    /** The enum field the list filters by. */
    private static final String SEVERITY = "severity";

    /** The to-one field the list filters by. */
    private static final String TEAM = "team";

    /** The fixture entity's simple name. */
    private static final String ENTITY = "Ticket";

    /** The enum's simple name. */
    private static final String SEVERITY_TYPE = "Severity";

    /** The related entity's simple name. */
    private static final String TEAM_TYPE = "Team";

    /** The id type of the fixture entity. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    @Test
    void shouldSendTheSelectionToTheServerWhenTheListIsOnline() {

        final String holder = new ComposeStateGenerator(metadata(), view(false), StoreFileConfigs.none()).generate();

        assertThat(holder).contains("teamIdIn = mutableState.value.filter.team.toList().ifEmpty { null }")
            .contains("severityIn = mutableState.value.filter.severity.mapNotNull")
            .contains("public fun toggleFilter(facet: String, value: String)")
            .contains("val filter: TicketListFilter = TicketListFilter()")
            .doesNotContain("fun matches(");
    }

    @Test
    void shouldMatchTheRowsTheDeviceHoldsWhenTheListIsOffline() {

        final String holder = new ComposeStateGenerator(metadata(), view(true), StoreFileConfigs.none()).generate();

        assertThat(holder).contains("public fun matches(row: ")
            .contains("(team.isEmpty() || row.team?.id in team)")
            .contains("(severity.isEmpty() || row.severity?.name in severity)")
            .contains("items = allRows.filter(filter::matches)");
    }

    @Test
    void shouldLoadTheChoicesOfRelationshipTheListFiltersBy() {

        final String holder = new ComposeStateGenerator(metadata(), view(false), StoreFileConfigs.none()).generate();

        assertThat(holder).contains("private val teamOptionsSource: suspend () -> List<PickerOption>");
    }

    @Test
    void shouldDrawTheFilterControlAboveTheRows() {

        final String screens = new ComposeScreenGenerator(metadata(), view(false), StoreFileConfigs.none()).generate();

        assertThat(screens).contains("ListFilters(")
            .contains("selected = current.filter.severity")
            .contains("load = teamOptions.load")
            .contains("onToggle = state::toggleFilter")
            .contains("LaunchedEffect(state) { state.loadTeamOptions() }");
    }

    @Test
    void shouldOfferNoFilterWhenTheListDeclaresNone() {

        final FrontendViewModel view = FrontendViewModel.of(PATH, List.of(severityField(), teamField()), false,
            Set.of(FrontendViewModel.COMPOSE), false);

        final String holder = new ComposeStateGenerator(metadata(), view, StoreFileConfigs.none()).generate();

        assertThat(holder).contains("val items = client.findAll()").doesNotContain("ListFilter");
    }

    private static FrontendViewModel view(final boolean offline) {

        return FrontendViewModel
            .of(PATH, List.of(severityField(), teamField()), false, Set.of(FrontendViewModel.COMPOSE), offline)
            .withFacets(List.of(new ListFacet(severityField(), ListFacet.Kind.ENUM, "severityIn", severityType()),
                new ListFacet(teamField(), ListFacet.Kind.TO_ONE, "teamIdIn", UUID_TYPE)));
    }

    private static ClassName severityType() {

        return ClassName.get(PACKAGE_NAME, SEVERITY_TYPE);
    }

    private static FrontendFieldModel severityField() {

        return new FrontendFieldModel(SEVERITY, SEVERITY_TYPE, severityType(), true, true, false,
            FieldSurface.of(new FieldListing(false, true), FieldConstraints.none()));
    }

    private static FrontendFieldModel teamField() {

        return new FrontendFieldModel(TEAM, TEAM_TYPE, ClassName.get(PACKAGE_NAME, TEAM_TYPE), false, false, false,
            new FieldSurface(new FieldListing(false, true), FieldConstraints.none(),
                new FieldLink(FieldLink.LinkKind.TO_ONE, TEAM_TYPE, "teams")));
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, ClassName.get(PACKAGE_NAME, ENTITY),
                ClassName.get(PACKAGE_NAME, "TicketEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
