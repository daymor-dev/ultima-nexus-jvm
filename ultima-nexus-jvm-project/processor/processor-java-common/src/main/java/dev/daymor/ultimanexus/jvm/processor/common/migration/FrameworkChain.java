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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * The framework scripts that join a migration chain: the tables the build selected, minus any an entity already
 * maps, with every problem of the selection reported as a refusal.
 *
 * {@snippet :
 *
 * List<FrameworkScript> scripts = FrameworkChain.scripts(environment, models, refusals);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrameworkChain {

    private FrameworkChain() {

        // Not instantiable
    }

    /**
     * Selects the scripts to add to the chain.
     *
     * <p>
     * A table an entity maps is refused rather than created twice, with a message naming both.
     * </p>
     *
     * @param  environment the host compiler services.
     * @param  models      the tables the entities map.
     * @param  refusals    receives a refusal for every problem found.
     * @return             the scripts to add, in versioning order.
     */
    static List<FrameworkScript> scripts(
        final SourceEnvironment environment, final List<SchemaModel> models, final List<MigrationRefusal> refusals) {

        final FrameworkSelection selection = FrameworkTables.select(environment);
        selection.problems().forEach(problem -> refusals.add(MigrationRefusal.ofLock(problem)));
        final List<FrameworkScript> usable = new ArrayList<>();

        for (final FrameworkScript script: selection.scripts()) {

            final Optional<SchemaModel> mapped
                = models.stream().filter(model -> script.tables().contains(model.tableName())).findFirst();

            if (mapped.isPresent()) {

                refusals.add(MigrationRefusal.ofLock("The framework creates table "
                    + mapped.get().tableName()
                    + " for the module named in '"
                    + FrameworkTables.OPTION
                    + "', but entity "
                    + mapped.get().entityName()
                    + " maps the same table. Rename the entity's table, or remove the framework table from the option "
                    + "with a leading '-'."));
            } else {

                usable.add(script);
            }
        }
        return usable;
    }
}
