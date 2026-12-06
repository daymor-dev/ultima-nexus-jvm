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

/**
 * One column of an entity's key, which every reference to the entity copies
 * in type.
 *
 * {@snippet :
 *
 * KeyColumn id = new KeyColumn("id", JavaColumnTypes.column("uuid", SqlTypeFamily.UUID));
 * }
 *
 * @param  name   the physical column name.
 * @param  column the column's type.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record KeyColumn(String name, SchemaSnapshot.Column column) {

    /**
     * Returns the same column as a reference to it: a foreign key holds a
     * copy of the key's value, which the database never generates for it.
     *
     * @return the column's type without a generated value.
     */
    SchemaSnapshot.Column asReference() {

        return new SchemaSnapshot.Column(column.declaredType(), column.family(), false, false);
    }
}
