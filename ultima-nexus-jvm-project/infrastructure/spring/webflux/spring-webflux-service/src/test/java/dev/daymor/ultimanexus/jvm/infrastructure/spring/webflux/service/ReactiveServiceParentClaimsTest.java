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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortWritableParent;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Unit tests for the parent an entity owned through its parent is written under.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceParentClaimsTest {

    /** The caller. */
    private static final String CALLER = "alice";

    /** The parent the caller may write. */
    private static final String WRITABLE = "writable-parent";

    /** The parent the caller may only read, or that does not exist. */
    private static final String FOREIGN = "foreign-parent";

    /** Answers that the caller may write one parent and no other. */
    private static final ReactiveOutputPortWritableParent PARENTS
        = (scope, parentId) -> ReactorFlow.toFlow(Mono.just(WRITABLE.equals(parentId)));

    /** Resolves every claim by asking the port which parent the model names. */
    private static final ReactiveServiceParentClaims<Row> CLAIMS = new ReactiveServiceParentClaims<>() {

        @Override
        public @Nullable Object parentIdOf(final Row model) {

            return model.parent();
        }

        @Override
        public ReactiveOutputPortWritableParent getReactiveOutputPortWritableParent() {

            return PARENTS;
        }

        @Override
        public String getParentName() {

            return "Parent";
        }

        @Override
        public String getModelName() {

            return "Row";
        }
    };

    @Test
    void shouldAcceptRowNamingWritableParent() {

        final Row row = new Row(WRITABLE);

        StepVerifier.create(CLAIMS.claiming(OwnershipScope.ownedOnly(CALLER), row)).expectNext(row).verifyComplete();
    }

    @Test
    void shouldAnswerNotFoundForUnwritableParent() {

        StepVerifier.create(CLAIMS.claiming(OwnershipScope.ownedOnly(CALLER), new Row(FOREIGN)))
            .expectError(NotFoundException.class)
            .verify();
    }

    @Test
    void shouldRefuseRowNamingNoParent() {

        StepVerifier.create(CLAIMS.claiming(OwnershipScope.ownedOnly(CALLER), new Row(null)))
            .expectError(RowOwnershipViolationException.class)
            .verify();
    }

    private record Row(@Nullable String parent) {}
}
