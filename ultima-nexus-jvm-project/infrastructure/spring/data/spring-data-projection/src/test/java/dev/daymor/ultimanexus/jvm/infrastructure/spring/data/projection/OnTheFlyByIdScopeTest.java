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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Arrays;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the specification the on-the-fly lookup by identifier runs with.
 *
 * <p>
 * An entity whose rows are not narrowed has no scope, and the lookup must still run: Spring Data JPA 4 refuses a
 * {@code null} operand of {@code and}, which answered every {@code ?fields=} lookup of such an entity with a 500.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OnTheFlyByIdScopeTest {

    /** The identifier looked up. */
    private static final int IDENTIFIER = 7;

    /** The name the identifier predicate answers to. */
    private static final String BY_ID = "id=" + IDENTIFIER;

    /** The name the scope's predicate answers to. */
    private static final String SCOPE = "scope";

    /** The criteria-builder method comparing two values. */
    private static final String EQUAL = "equal";

    /** The criteria-builder method conjoining predicates. */
    private static final String AND = "and";

    /** The object method the predicates answer to with their name. */
    private static final String TO_STRING = "toString";

    @Test
    void shouldLookTheRowUpByIdentifierAloneWhenTheEntityHasNoScope() {

        assertThat(render(OnTheFlyProjectionResolver.byIdWithin(IDENTIFIER, null))).isEqualTo(BY_ID);
    }

    @Test
    void shouldJoinTheScopeToTheIdentifierWhenTheEntityHasOne() {

        final Specification<Object> scope = (root, query, builder) -> predicate(SCOPE);

        assertThat(render(OnTheFlyProjectionResolver.byIdWithin(IDENTIFIER, scope))).isEqualTo(BY_ID + "&" + SCOPE);
    }

    private static String render(final Specification<Object> specification) {

        final Path<Object> path = proxy(Path.class, (self, method, args) -> unsupported(method.getName()));
        final Root<Object> root = proxy(Root.class, (self, method, args) -> path);
        final CriteriaQuery<Object> query = proxy(CriteriaQuery.class, (self, method, args) -> unsupported("q"));
        final CriteriaBuilder builder = proxy(CriteriaBuilder.class, (self, method, args) -> {

            if (EQUAL.equals(method.getName())) {

                return predicate("id=" + args[1]);
            }

            if (AND.equals(method.getName())) {

                return predicate(String.join("&", Arrays.stream(flatten(args)).map(Object::toString).toList()));
            }
            return unsupported(method.getName());
        });

        return specification.toPredicate(root, query, builder).toString();
    }

    private static Object[] flatten(final Object... args) {

        if (args.length == 1 && args[0] instanceof final Object[] nested) {

            return nested;
        }
        return args;
    }

    private static Predicate predicate(final String name) {

        return proxy(Predicate.class, (self, method, args) -> {

            if (TO_STRING.equals(method.getName())) {

                return name;
            }
            return unsupported(method.getName());
        });
    }

    private static Object unsupported(final String method) {

        throw new UnsupportedOperationException(method);
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(final Class<?> type, final InvocationHandler handler) {

        return (T) Proxy.newProxyInstance(Thread.currentThread().getContextClassLoader(), new Class<?>[] {
            type
        }, handler);
    }
}
