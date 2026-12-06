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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrameworkTables}: which framework tables a build selects, and the pgvector script its
 * options shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkTablesTest {

    /** The pgvector dimension the tests build with. */
    private static final Map<String, String> DIMENSION = Map.of(FrameworkTables.PGVECTOR_DIMENSION_OPTION, "768");

    /** The token selecting nothing. */
    private static final String NONE = "none";

    /** The token selecting every module on the classpath. */
    private static final String AUTO = "auto";

    /** The script creating the feature-flag table. */
    private static final String FLAG_SCRIPT = "create_feature_flag_override";

    /** The script adding the index of the sign-in purge, after the creating script shipped. */
    private static final String ACCOUNT_INDEX_SCRIPT = "add_account_sign_in_index";

    /** The script creating the account tables. */
    private static final String ACCOUNT_SCRIPT = "create_account";

    /** The script creating the job table. */
    private static final String JOB_SCRIPT = "create_background_job";

    /** The script giving every background job its tenant. */
    private static final String JOB_TENANT_SCRIPT = "add_background_job_tenant";

    private static FrameworkSelection select(final String option, final Set<String> classpath) {

        return FrameworkTables.select(Map.of(FrameworkTables.OPTION, option), classpath::contains);
    }

    private static List<String> names(final FrameworkSelection selection) {

        return selection.scripts().stream().map(FrameworkScript::name).toList();
    }

    @Test
    void shouldSelectNothingWhenTheOptionIsAbsent() {

        final FrameworkSelection selection = FrameworkTables.select(Map.of(), name -> true);

        assertThat(selection.scripts()).isEmpty();
        assertThat(selection.problems()).isEmpty();
    }

    @Test
    void shouldSelectNothingForNone() {

        assertThat(select(NONE, Set.of()).scripts()).isEmpty();
    }

    @Test
    void shouldSelectNamedTablesInVersioningOrderWhateverTheOptionOrder() {

        final FrameworkSelection selection = select("background-jobs, feature-flags,transition-history", Set.of());

        assertThat(names(selection)).containsExactly(FLAG_SCRIPT, "create_transition_history", JOB_SCRIPT,
            JOB_TENANT_SCRIPT);
        assertThat(selection.problems()).isEmpty();
    }

    @Test
    void shouldSelectAllEightAccountTablesInOneIdempotentScript() {

        final FrameworkSelection selection = select(FrameworkTables.ACCOUNT, Set.of());

        assertThat(selection.problems()).isEmpty();
        assertThat(names(selection)).as("the creating script, then the index added after it shipped")
            .containsExactly(ACCOUNT_SCRIPT, ACCOUNT_INDEX_SCRIPT);
        assertThat(selection.scripts()).first().satisfies(script -> {

            assertThat(script.name()).isEqualTo(ACCOUNT_SCRIPT);
            assertThat(script.tables()).containsExactlyInAnyOrder("local_account", "local_account_role",
                "account_sign_in_state", "account_sign_in", "account_refresh_token", "account_one_time_token",
                "account_federated_link", "account_federated_code");
            assertThat(script.sql().lines().filter(line -> line.startsWith("CREATE ")))
                .allMatch(line -> line.contains("IF NOT EXISTS"));
        });
    }

    @Test
    void shouldSelectTheAccountTablesForAutoWhenAnAccountStoreIsOnTheClasspath() {

        final Set<String> classpath = Set.of(FrameworkTables.storeClasses(FrameworkTables.ACCOUNT).getLast());

        assertThat(names(select(AUTO, classpath))).containsExactly(ACCOUNT_SCRIPT, ACCOUNT_INDEX_SCRIPT);
    }

    @Test
    void shouldSelectTheTableOfEveryModuleOnTheClasspathForAuto() {

        final Set<String> classpath = Set.of(FrameworkTables.storeClasses(FrameworkTables.FEATURE_FLAGS).getLast(),
            FrameworkTables.storeClasses(FrameworkTables.BACKGROUND_JOBS).getFirst());

        assertThat(names(select(AUTO, classpath))).containsExactly(FLAG_SCRIPT, JOB_SCRIPT, JOB_TENANT_SCRIPT);
    }

    @Test
    void shouldSelectNothingForAutoWhenNoModuleIsOnTheClasspath() {

        assertThat(select(AUTO, Set.of()).scripts()).isEmpty();
    }

    @Test
    void shouldRemoveTableWithLeadingMinus() {

        final Set<String> classpath = Set.of(FrameworkTables.storeClasses(FrameworkTables.FEATURE_FLAGS).getFirst(),
            FrameworkTables.storeClasses(FrameworkTables.TRANSITION_HISTORY).getFirst());

        assertThat(names(select(AUTO + ",-" + FrameworkTables.TRANSITION_HISTORY, classpath)))
            .containsExactly(FLAG_SCRIPT);
    }

    @Test
    void shouldRefuseAnUnknownTableAndNameTheKnownOnes() {

        final FrameworkSelection selection = select("pgvecter", Set.of());

        assertThat(selection.scripts()).isEmpty();
        assertThat(selection.problems()).singleElement()
            .satisfies(problem -> assertThat(problem).contains("'pgvecter'")
                .contains(String.join(", ", FrameworkTables.identifiers())));
    }

    @Test
    void shouldRefuseAnUnknownTableToRemove() {

        assertThat(select("-nothing", Set.of()).problems()).singleElement()
            .satisfies(problem -> assertThat(problem).contains("'nothing'"));
    }

    @Test
    void shouldDeclareEveryOptionItReads() {

        assertThat(FrameworkTables.options()).containsExactlyInAnyOrder(FrameworkTables.OPTION,
            FrameworkTables.PGVECTOR_TABLE_OPTION, DIMENSION.keySet().iterator().next(),
            FrameworkTables.PGVECTOR_METRIC_OPTION, FrameworkTables.PGVECTOR_INDEX_OPTION);
    }

    @Test
    void shouldNameTheSwitchOfEveryModuleThatCreatesItsTableAtStartup() {

        final List<String> withoutSwitch = FrameworkTables.identifiers()
            .stream()
            .filter(identifier -> FrameworkTables.initializeSchemaProperty(identifier) == null)
            .toList();

        assertThat(withoutSwitch).as("the modules that ship their DDL as text and never run it")
            .containsExactlyInAnyOrder(FrameworkTables.TRANSITION_HISTORY, FrameworkTables.ACCOUNT);
        assertThat(FrameworkTables.identifiers()
            .stream()
            .map(FrameworkTables::initializeSchemaProperty)
            .filter(Objects::nonNull))
            .allSatisfy(property -> assertThat(property).startsWith("ultima-nexus.").endsWith(".initialize-schema"))
            .doesNotHaveDuplicates();
    }

    @Test
    void shouldPublishTheSwitchesAtTheLocationTheRuntimeReads() {

        assertThat(FrameworkTables.SWITCHES_RESOURCE).isEqualTo("META-INF/db/framework-tables.properties");
    }
}
