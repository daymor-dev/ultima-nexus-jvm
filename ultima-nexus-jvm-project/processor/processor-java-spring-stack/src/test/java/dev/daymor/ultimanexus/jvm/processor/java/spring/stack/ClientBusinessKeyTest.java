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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code findByBusinessKey} operation the generated typed Java client and multiplatform client
 * offer for an entity declaring {@code @BusinessKey}.
 *
 * <p>
 * The operation mirrors the route the server exposes: one {@code {value}} segment for a one-property key, one segment
 * per property for a compound key, and none for an entity that declares no key.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientBusinessKeyTest {

    /** The lookup's name. */
    private static final String LOOKUP = "findByBusinessKey";

    /** The first key property. */
    private static final String TRACK = AggregateFixtures.TRACK;

    /** The second key property of the compound key. */
    private static final String PLAYED_AT = AggregateFixtures.PLAYED_AT;

    /** The one-property key. */
    private static final BusinessKeyField SINGLE
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component(TRACK, ClassName.get(String.class))));

    /** The compound key. */
    private static final BusinessKeyField COMPOUND
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component(TRACK, ClassName.get(String.class)),
            new BusinessKeyField.Component(PLAYED_AT, ClassName.get(Long.class))));

    @Test
    void shouldLookUpRowByValueOfOnePropertyKeyInTypedClient() {

        final String code = typed(SINGLE);

        assertThat(code).contains("public PlayEntity " + LOOKUP + "(final String track)")
            .contains("\"/plays/by-business-key/{value}\"")
            .contains(".pathVariable(\"value\", track)");
    }

    @Test
    void shouldLookUpRowByEveryPropertyOfCompoundKeyInTypedClient() {

        final String code = typed(COMPOUND);

        assertThat(code).contains(LOOKUP + "(final String track, final Long playedAt)")
            .contains("\"/plays/by-business-key/{track}/{playedAt}\"")
            .contains(".pathVariable(\"track\", track)")
            .contains(".pathVariable(\"playedAt\", playedAt)");
    }

    @Test
    void shouldOfferNoLookupInTheTypedClientWhenNoBusinessKeyIsDeclared() {

        assertThat(typed(BusinessKeyField.NONE)).doesNotContain(LOOKUP);
    }

    @Test
    void shouldLookUpRowByValueOfOnePropertyKeyInMultiplatformClient() {

        final String code = kmp(SINGLE);

        assertThat(code).contains("public suspend fun " + LOOKUP + "(")
            .contains("pathTemplate = \"/plays/by-business-key/{value}\"")
            .contains("pathVariables = mapOf(\"value\" to track)");
    }

    @Test
    void shouldLookUpRowByEveryPropertyOfCompoundKeyInMultiplatformClient() {

        final String code = kmp(COMPOUND);

        assertThat(code).contains("pathTemplate = \"/plays/by-business-key/{track}/{playedAt}\"")
            .contains("\"track\" to track")
            .contains("\"playedAt\" to playedAt");
    }

    @Test
    void shouldOfferNoLookupInTheMultiplatformClientWhenNoBusinessKeyIsDeclared() {

        assertThat(kmp(BusinessKeyField.NONE)).doesNotContain(LOOKUP);
    }

    private static String typed(final BusinessKeyField key) {

        return new TypedClientGenerator(metadata(key), "test.Processor", AggregateFixtures.PLAYS, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), ClientCapabilities.none()).generate().toString();
    }

    private static String kmp(final BusinessKeyField key) {

        return new KmpClientGenerator(metadata(key), AggregateFixtures.PLAYS, "", QueryConfig.disabled(),
            ProjectionConfig.disabled(), ClientCapabilities.none()).generate();
    }

    private static EntityMetadata metadata(final BusinessKeyField key) {

        return AggregateFixtures.play(CrudOperationSet.of("FIND_ALL"), key);
    }
}
