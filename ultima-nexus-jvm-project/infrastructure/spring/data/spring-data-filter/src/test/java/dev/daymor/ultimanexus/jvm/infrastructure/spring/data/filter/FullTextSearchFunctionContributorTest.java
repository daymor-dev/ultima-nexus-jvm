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

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.query.sqm.function.SqmFunctionDescriptor;
import org.hibernate.query.sqm.function.SqmFunctionRegistry;
import org.hibernate.query.sqm.produce.function.PatternFunctionDescriptorBuilder;
import org.hibernate.type.BasicType;
import org.hibernate.type.BasicTypeRegistry;
import org.hibernate.type.StandardBasicTypes;
import org.hibernate.type.spi.TypeConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link FullTextSearchFunctionContributor}
 * verifying that the {@code fts_matches} and {@code fts_rank}
 * pattern descriptors are registered against
 * Hibernate's {@link SqmFunctionRegistry}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class FullTextSearchFunctionContributorTest {

    /** Common query fragment shared by both pattern descriptors. */
    private static final String QUERY_FRAGMENT = "plainto_tsquery('english', cast(?2 as text))";

    /** Expected pattern bound to {@code fts_matches}. */
    private static final String MATCHES_PATTERN = "(?1 @@ " + QUERY_FRAGMENT + ")";

    /** Expected pattern bound to {@code fts_rank}. */
    private static final String RANK_PATTERN = "ts_rank(?1, " + QUERY_FRAGMENT + ")";

    /** The Hibernate contribution facade. */
    @Mock
    private FunctionContributions contributions;

    /** The function registry that must receive both {@code fts_matches} and {@code fts_rank} bindings. */
    @Mock
    private SqmFunctionRegistry functionRegistry;

    /** The type configuration carrying the basic-type registry. */
    @Mock
    private TypeConfiguration typeConfiguration;

    /** The basic-type registry used to resolve the boolean / float invariant types. */
    @Mock
    private BasicTypeRegistry basicTypeRegistry;

    /** The resolved boolean basic type returned for {@code fts_matches}. */
    @Mock
    @SuppressWarnings("rawtypes")
    private BasicType booleanBasicType;

    /** The resolved float basic type returned for {@code fts_rank}. */
    @Mock
    @SuppressWarnings("rawtypes")
    private BasicType floatBasicType;

    /** The pattern-builder mock returned by the registry for the matches descriptor. */
    @Mock
    private PatternFunctionDescriptorBuilder matchesBuilder;

    /** The pattern-builder mock returned by the registry for the rank descriptor. */
    @Mock
    private PatternFunctionDescriptorBuilder rankBuilder;

    @Test
    void shouldRegisterMatchesAndRankPatternsWithCorrectArityAndTypes() {

        given(contributions.getFunctionRegistry()).willReturn(functionRegistry);
        given(contributions.getTypeConfiguration()).willReturn(typeConfiguration);
        given(typeConfiguration.getBasicTypeRegistry()).willReturn(basicTypeRegistry);
        doReturn(booleanBasicType).when(basicTypeRegistry).resolve(StandardBasicTypes.BOOLEAN);
        doReturn(floatBasicType).when(basicTypeRegistry).resolve(StandardBasicTypes.FLOAT);
        given(functionRegistry.patternDescriptorBuilder(FullTextSearchFunctionContributor.FTS_MATCHES, MATCHES_PATTERN))
            .willReturn(matchesBuilder);
        given(functionRegistry.patternDescriptorBuilder(FullTextSearchFunctionContributor.FTS_RANK, RANK_PATTERN))
            .willReturn(rankBuilder);
        given(matchesBuilder.setExactArgumentCount(2)).willReturn(matchesBuilder);
        given(matchesBuilder.setInvariantType(booleanBasicType)).willReturn(matchesBuilder);
        given(matchesBuilder.register()).willReturn(mock(SqmFunctionDescriptor.class));
        given(rankBuilder.setExactArgumentCount(2)).willReturn(rankBuilder);
        given(rankBuilder.setInvariantType(floatBasicType)).willReturn(rankBuilder);
        given(rankBuilder.register()).willReturn(mock(SqmFunctionDescriptor.class));

        new FullTextSearchFunctionContributor().contributeFunctions(contributions);

        then(matchesBuilder).should().setExactArgumentCount(2);
        then(matchesBuilder).should().setInvariantType(booleanBasicType);
        then(matchesBuilder).should().register();
        then(rankBuilder).should().setExactArgumentCount(2);
        then(rankBuilder).should().setInvariantType(floatBasicType);
        then(rankBuilder).should().register();
    }
}
