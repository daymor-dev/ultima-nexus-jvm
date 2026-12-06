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

package dev.daymor.ultimanexus.jvm.example.spring.performance;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * Quote entity exercising the performance archetype end to end.
 *
 * <p>
 * The record names no {@code @Persist*} annotation on purpose: the
 * archetype supplies the persistence default, so this entity proves that
 * the performance stack resolves to R2DBC. Serialization likewise comes
 * from the archetype: the generated DTO carries {@code @CompiledJson}, so
 * DSL-JSON writes its converter at compile time and the request and
 * response path runs without reflection.
 * </p>
 *
 * {@snippet :
 *
 * Quote quote = new Quote(null, "ACME", new BigDecimal("12.5000"));
 * }
 *
 * @param  id         The unique identifier.
 * @param  symbol     The instrument symbol.
 * @param  price      The quoted price.
 * @param  instrument The instrument this quote prices.
 * @param  sectors    The market sectors this quote is classified under.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@Bulk(operations = BulkOperation.SAVE_ALL)
@GenerateDto
@GenerateStack
@Queryable(filterable = true)
@ExposeReactiveRest
@GenerateTests(performance = true)
public record Quote(
    @Nullable UUID id, String symbol, BigDecimal price,

    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = {
        RelationshipFeature.FIND, RelationshipFeature.SUB_RESOURCE
    }) @Nullable Instrument instrument,

    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Sector> sectors){

}
