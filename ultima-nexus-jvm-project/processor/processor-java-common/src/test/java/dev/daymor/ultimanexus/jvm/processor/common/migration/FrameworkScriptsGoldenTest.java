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

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the checksum of every script the framework owns, so a table cannot change without a migration.
 *
 * <p>
 * A database that applied a script keeps it: Flyway and Liquibase refuse an applied script whose text changed. When
 * a framework module changes its table, edit nothing here that already exists: add the change as a script of its own
 * under a new name, and add its checksum to the expectations below. This test fails the moment an existing script's
 * text changes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkScriptsGoldenTest {

    /** The checksum each script has had since it first shipped, by script name. */
    private static final Map<String, String> SHIPPED = Map.ofEntries(
        Map.entry("create_embedding_store", "sha256=4c0fdbc21d99a6ddebc8e6a0c649bd27e4e5ab93f4de0fa3c7bea009d78d360d"),
        Map.entry("create_feature_flag_override",
            "sha256=73372d6884be28367c9aee3f656f0f37f12b37d0d4d7f3ffa991d9911003c674"),
        Map.entry("create_transition_history",
            "sha256=2c1580d17199e60af12e51047d4391020860b55ecb1e1607e5f2aeb3e31a7f1f"),
        Map.entry("create_background_job", "sha256=df1ac8ac86c55fef70789fe8dd286563b1d5f78ab41aaffe0c2ddcb9b549bf4e"),
        Map.entry("create_webhook", "sha256=9568c5e078e4ce28e8a3739fb2d4ea6b793e8496495ed1551ec298a3e40ff9c3"),
        Map.entry("create_saga_log", "sha256=568e59e3f340018ff0a65f923b85dd8c7e0d911a8129be3188c9d6de7ae76fd1"),
        Map.entry("create_entity_history", "sha256=2a9a6922bf60d626606a43d448d56a6a8d3974a7a4ccbab1cad43397e1af9ab1"),
        Map.entry("create_subject_key", "sha256=c25f72faa61682045df250fcc7642a3cf5c66aa74be98d19d52b714b6c3599f2"),
        Map.entry("create_ultima_ai_usage", "sha256=da319137c6c8d17af3db57a04460e23a9b57fdde2f80c562115f6a98d9ea05e4"),
        Map.entry("create_un_event_outbox", "sha256=209481fd4135ca2fd21e7eba0b8a1c8a5a6d53a071a735608cfe5d88518e1b56"),
        Map.entry("create_account", "sha256=26948df03f6069fc7a9b43b5230963e45b13110fd696b45b948cfeabed53ab16"),
        Map.entry("add_account_sign_in_index",
            "sha256=d8d98441dd0ea82f86f24b34e6141e7aaa7776b6a0b070139db65175a1df01f5"),
        Map.entry("add_background_job_tenant",
            "sha256=aeb145515d1ea5f804c1581df58a2e8ab5a4ca3cf56e0d6b335e1d941486ac21"),
        Map.entry("add_embedding_store_tenant",
            "sha256=049273506c325694d4dde5f71f47d32ab915ebcb1f47b77b65c756dcf88a555b"));

    @Test
    void shouldKeepTheChecksumOfEveryShippedScript() {

        final FrameworkSelection selection
            = FrameworkTables.select(Map.of(FrameworkTables.OPTION, String.join(",", FrameworkTables.identifiers()),
                FrameworkTables.PGVECTOR_DIMENSION_OPTION, "768"), name -> false);

        assertThat(selection.problems()).isEmpty();
        assertThat(selection.scripts()).extracting(FrameworkScript::name)
            .containsExactlyInAnyOrderElementsOf(SHIPPED.keySet());

        for (final FrameworkScript script: selection.scripts()) {

            assertThat(script.checksum())
                .as("the shipped text of %s must not change; add a script of its own instead", script.name())
                .isEqualTo(SHIPPED.get(script.name()));
        }
    }
}
