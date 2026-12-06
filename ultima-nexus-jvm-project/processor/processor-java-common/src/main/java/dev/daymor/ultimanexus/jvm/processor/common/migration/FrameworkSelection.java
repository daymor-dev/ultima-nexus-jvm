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

/**
 * What a build selected of the framework's tables: the scripts to add, and what it asked for that cannot be
 * honoured.
 *
 * {@snippet :
 *
 * FrameworkSelection selection = FrameworkTables.select(environment);
 *
 * List<FrameworkScript> scripts = selection.scripts();
 * }
 *
 * @param  scripts  the selected scripts, in the order they are versioned.
 * @param  problems the diagnostics, each naming the option to correct.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
record FrameworkSelection(List<FrameworkScript> scripts, List<String> problems) {

    /**
     * Creates the selection with immutable copies.
     *
     * @param scripts  the selected scripts.
     * @param problems the diagnostics.
     */
    FrameworkSelection {

        scripts = List.copyOf(scripts);
        problems = List.copyOf(problems);
    }
}
