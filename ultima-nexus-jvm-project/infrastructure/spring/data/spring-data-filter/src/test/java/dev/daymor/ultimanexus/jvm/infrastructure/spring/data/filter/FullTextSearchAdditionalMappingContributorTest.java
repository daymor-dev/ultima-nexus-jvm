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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.List;

import org.hibernate.boot.model.relational.AuxiliaryDatabaseObject;
import org.hibernate.boot.model.relational.SqlStringGenerationContext;
import org.hibernate.boot.spi.AdditionalMappingContributions;
import org.hibernate.mapping.Column;
import org.hibernate.mapping.Table;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for
 * {@link FullTextSearchAdditionalMappingContributor#registerTsvectorIndexes}
 * verifying that a {@code GIN} index auxiliary database object
 * is contributed for every {@code tsvector}-typed column found
 * in the in-flight metadata, and that columns with non-tsvector
 * types are skipped.
 *
 * <p>
 * Drives the package-private static helper directly because
 * {@link org.hibernate.mapping.PersistentClass} is sealed and
 * cannot be mocked by Mockito 5.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class FullTextSearchAdditionalMappingContributorTest {

    /** Sample table name used by the contribution tests. */
    private static final String TABLE_NAME = "searchable_article";

    /** Sample tsvector column name. */
    private static final String SEARCH_VECTOR_COLUMN = "search_vector";

    /** Tsvector column-definition fragment seen on generated entities. */
    private static final String TSVECTOR_DEFINITION
        = "tsvector GENERATED ALWAYS AS (to_tsvector('english', coalesce(title, ''))) STORED";

    /** SQL type used by the negative-control scalar column. */
    private static final String VARCHAR_TYPE = "varchar(255)";

    /** Expected create-index DDL fragment used in the assertion. */
    private static final String EXPECTED_CREATE_INDEX
        = "create index if not exists idx_searchable_article_search_vector "
            + "on searchable_article using GIN (search_vector)";

    /** Expected drop-index DDL fragment used in the assertion. */
    private static final String EXPECTED_DROP_INDEX = "drop index if exists idx_searchable_article_search_vector";

    /** The contribution facade fed to the contributor. */
    @Mock
    private AdditionalMappingContributions contributions;

    /** SQL string generation context fed to the captured auxiliary object's create / drop methods. */
    @Mock
    private SqlStringGenerationContext sqlContext;

    @Test
    void shouldContributeGinIndexForTsvectorColumn() {

        final Column tsvectorColumn = mock(Column.class);
        given(tsvectorColumn.getSqlType()).willReturn(TSVECTOR_DEFINITION);
        given(tsvectorColumn.getName()).willReturn(SEARCH_VECTOR_COLUMN);
        final Column scalarColumn = mock(Column.class);
        given(scalarColumn.getSqlType()).willReturn(VARCHAR_TYPE);
        final Table table = mock(Table.class);
        given(table.getColumns()).willReturn(List.of(tsvectorColumn, scalarColumn));
        given(table.getName()).willReturn(TABLE_NAME);

        FullTextSearchAdditionalMappingContributor.registerTsvectorIndexes(contributions, List.of(table));

        final ArgumentCaptor<AuxiliaryDatabaseObject> captor = ArgumentCaptor.forClass(AuxiliaryDatabaseObject.class);
        then(contributions).should().contributeAuxiliaryDatabaseObject(captor.capture());
        final AuxiliaryDatabaseObject contributed = captor.getValue();
        assertThat(contributed.sqlCreateStrings(sqlContext)).hasSize(1);
        assertThat(contributed.sqlCreateStrings(sqlContext)[0]).isEqualToIgnoringCase(EXPECTED_CREATE_INDEX);
        assertThat(contributed.sqlDropStrings(sqlContext)).hasSize(1);
        assertThat(contributed.sqlDropStrings(sqlContext)[0]).isEqualToIgnoringCase(EXPECTED_DROP_INDEX);
    }

    @Test
    void shouldSkipColumnsWithoutTsvectorType() {

        final Column scalarColumn = mock(Column.class);
        given(scalarColumn.getSqlType()).willReturn(VARCHAR_TYPE);
        final Table table = mock(Table.class);
        given(table.getColumns()).willReturn(List.of(scalarColumn));

        FullTextSearchAdditionalMappingContributor.registerTsvectorIndexes(contributions, List.of(table));

        then(contributions).should(never()).contributeAuxiliaryDatabaseObject(any(AuxiliaryDatabaseObject.class));
    }
}
