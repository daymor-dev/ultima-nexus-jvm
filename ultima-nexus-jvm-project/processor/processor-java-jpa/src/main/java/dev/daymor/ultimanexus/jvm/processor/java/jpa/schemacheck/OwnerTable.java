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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;

/**
 * The entity whose fields are being mapped, with the table they map into by
 * default, the key every table it owns references, and the secondary tables a
 * field may be routed to.
 *
 * {@snippet :
 *
 * OwnerTable owner = new OwnerTable(entity, "company", key, Set.of("company_detail"));
 * }
 *
 * @param  entity          the entity type.
 * @param  table           its own table.
 * @param  key             its key columns.
 * @param  secondaryTables the secondary tables it declares.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
record OwnerTable(ClassName entity, String table, List<KeyColumn> key, Set<String> secondaryTables) {

    /**
     * Defensively copies the key and the secondary tables, keeping their
     * declaration order.
     */
    OwnerTable {

        key = List.copyOf(key);
        secondaryTables = Collections.unmodifiableSet(new LinkedHashSet<>(secondaryTables));
    }

    /**
     * Returns where a mapped entity is named in a report.
     *
     * @param  field the field concerned.
     * @return       the entity's simple name and the field.
     */
    String where(final String field) {

        return "field " + entity.simpleName() + '.' + field;
    }
}
