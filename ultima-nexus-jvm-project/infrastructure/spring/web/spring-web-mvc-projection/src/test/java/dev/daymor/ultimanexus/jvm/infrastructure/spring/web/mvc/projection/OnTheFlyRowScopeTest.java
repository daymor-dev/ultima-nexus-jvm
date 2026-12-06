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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how an on-the-fly read joins the controller's row scope to the read's own specification.
 *
 * <p>
 * The scope is what keeps an owned entity's {@code ?fields=} read to the caller's own rows, so the tests pin that
 * it is always part of the statement and that a request's specification can only narrow it further.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OnTheFlyRowScopeTest {

    /** The name the scope's predicate answers to. */
    private static final String SCOPE = "scope";

    /** The name the request specification's predicate answers to. */
    private static final String REQUEST = "request";

    /** The criteria-builder method that conjoins predicates. */
    private static final String AND = "and";

    /** The object method the predicates answer to with their name. */
    private static final String TO_STRING = "toString";

    /** Separates the names of the conjoined predicates. */
    private static final String CONJUNCTION = "&";

    @Test
    void shouldLeaveTheReadUnnarrowedWhenTheEntityDeclaresNoScope() {

        final Specification<Object> request = specification(REQUEST);

        assertThat(MvcControllerOnTheFlyProjectedSupport.narrowed(null, request)).isSameAs(request);
        assertThat(MvcControllerOnTheFlyProjectedSupport.<Object>narrowed(null, null)).isNull();
    }

    @Test
    void shouldReadWithTheScopeAloneWhenTheRequestCarriesNoSpecification() {

        final Specification<Object> scope = specification(SCOPE);

        final Specification<Object> narrowed = MvcControllerOnTheFlyProjectedSupport.narrowed(scope, null);

        assertThat(conjuncts(narrowed)).containsExactly(SCOPE);
    }

    @Test
    void shouldJoinTheRequestSpecificationToTheScopeInsteadOfReplacingIt() {

        final Specification<Object> narrowed
            = MvcControllerOnTheFlyProjectedSupport.narrowed(specification(SCOPE), specification(REQUEST));

        assertThat(conjuncts(narrowed)).containsExactly(SCOPE, REQUEST);
    }

    @Test
    void shouldDefaultTheControllerRowScopeToNoNarrowing() throws NoSuchMethodException {

        assertThat(MvcControllerOnTheFlyProjectedSupport.class.getMethod("getOnTheFlyRowScope").isDefault()).isTrue();
    }

    private static Specification<Object> specification(final String name) {

        return (root, query, builder) -> predicate(name);
    }

    // The names of the predicates the specification renders, in the order a database would AND them.
    private static List<String> conjuncts(final Specification<Object> specification) {

        final Root<Object> root = proxy(Root.class, (self, method, args) -> unsupported(method.getName()));
        final CriteriaQuery<Object> query
            = proxy(CriteriaQuery.class, (self, method, args) -> unsupported(method.getName()));
        final CriteriaBuilder builder = proxy(CriteriaBuilder.class, (self, method, args) -> {

            if (AND.equals(method.getName())) {

                return predicate(String.join(CONJUNCTION, namesOf(args)));
            }
            return unsupported(method.getName());
        });
        final Predicate rendered = specification.toPredicate(root, query, builder);

        assertThat(rendered).isNotNull();
        return List.of(rendered.toString().split(CONJUNCTION));
    }

    private static List<String> namesOf(final Object... args) {

        final List<String> names = new ArrayList<>();

        for (final Object arg: args) {

            if (arg instanceof final Object[] nested) {

                names.addAll(namesOf(nested));
            } else {

                names.add(arg.toString());
            }
        }
        return names;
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
