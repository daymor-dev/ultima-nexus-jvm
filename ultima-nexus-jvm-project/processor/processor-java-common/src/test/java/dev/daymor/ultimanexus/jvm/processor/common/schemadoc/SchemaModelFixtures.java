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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.List;

/**
 * Shared {@link SchemaModel} fixtures for the schema-documentation
 * renderer tests, centralising the column / table literals so each
 * test reads as behaviour rather than data setup.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SchemaModelFixtures {

    /** SQL type for UUID identifiers. */
    static final String UUID = "uuid";

    /** SQL type for textual data. */
    static final String VARCHAR = "varchar";

    /** Company entity simple name. */
    static final String COMPANY = "Company";

    /** Tag entity simple name. */
    static final String TAG = "Tag";

    /** Department entity simple name. */
    static final String DEPARTMENT = "Department";

    /** The conventional primary-key column name. */
    static final String ID = "id";

    /** The foreign-key column referencing a company. */
    static final String COMPANY_FK = "company_id";

    /** The companies table name. */
    static final String COMPANIES_TABLE = "companies";

    /** The tags field / table name. */
    static final String TAGS = "tags";

    private SchemaModelFixtures() {

        // Not instantiable
    }

    static SchemaModel.Column idColumn() {

        return new SchemaModel.Column(ID, UUID, false, true, false);
    }

    static SchemaModel companyModel() {

        return new SchemaModel(COMPANY, COMPANIES_TABLE,
            List.of(idColumn(), new SchemaModel.Column("name", VARCHAR, false, false, false)), List.of());
    }

    static SchemaModel departmentModel() {

        return new SchemaModel(DEPARTMENT, "departments",
            List.of(idColumn(), new SchemaModel.Column(COMPANY_FK, UUID, true, false, true)),
            List.of(new SchemaModel.Relationship("company", COMPANY, SchemaModel.Cardinality.MANY_TO_ONE, true,
                COMPANY_FK)));
    }

    static SchemaModel tagModel() {

        return new SchemaModel(TAG, TAGS, List.of(idColumn()), List.of());
    }

    static SchemaModel companyWithTagsModel() {

        return new SchemaModel(COMPANY, COMPANIES_TABLE, List.of(idColumn()),
            List.of(new SchemaModel.Relationship(TAGS, TAG, SchemaModel.Cardinality.MANY_TO_MANY, true, "")));
    }
}
