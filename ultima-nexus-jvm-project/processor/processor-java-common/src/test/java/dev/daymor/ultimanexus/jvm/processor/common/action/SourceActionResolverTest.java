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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceMethod;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SourceActionResolver}.
 *
 * <p>
 * The resolver is pure over the neutral model, so these drive it with fakes
 * rather than a compiler; the model itself is verified against a real compiler
 * in its own backend's integration tests.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceActionResolverTest {

    /** The qualified name of the annotation that promotes a method to an action. */
    private static final String ACTION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Action";

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The single state component the fake type declares. */
    private static final String CODE = "code";

    /** A representative action method name. */
    private static final String REDEEM = "redeem";

    /** The primitive boolean return type. */
    private static final String BOOLEAN = "boolean";

    @Test
    void shouldClassifySelfMutationWhenMethodReturnsOwningType() {

        final FakeSourceMethod method = FakeSourceMethod.of(REDEEM, OWNER);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.actions()).singleElement()
            .satisfies(action -> assertThat(action.shape()).isEqualTo(ActionShape.SELF_MUTATION));
    }

    @Test
    void shouldClassifyVoidWhenMethodReturnsNothing() {

        final FakeSourceMethod method = FakeSourceMethod.of("audit", "void");
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.actions()).singleElement()
            .satisfies(action -> assertThat(action.shape()).isEqualTo(ActionShape.VOID));
    }

    @Test
    void shouldSkipAccessorWhenNameMatchesRecordComponent() {

        final FakeSourceMethod accessor = FakeSourceMethod.of(CODE, "java.lang.String");
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(accessor));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.isEmpty()).isTrue();
    }

    @Test
    void shouldSkipMethodWhenNotPublic() {

        final FakeSourceMethod method = FakeSourceMethod.of(REDEEM, OWNER).notPublic();
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.isEmpty()).isTrue();
    }

    @Test
    void shouldReportErrorWhenActionNameClashesWithCrudOperation() {

        final FakeSourceMethod method = FakeSourceMethod.of("save", OWNER);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final ActionCatalog catalog = SourceActionResolver.resolve(type, environment);

        assertThat(catalog.isEmpty()).isTrue();
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(error -> assertThat(error).contains("clashes with a generated CRUD operation"));
    }

    @Test
    void shouldReportErrorWhenActionIsOverloaded() {

        final FakeSourceMethod first = FakeSourceMethod.of(REDEEM, OWNER);
        final FakeSourceMethod second = FakeSourceMethod.of(REDEEM, OWNER);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(first, second));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final ActionCatalog catalog = SourceActionResolver.resolve(type, environment);

        assertThat(catalog.actions()).hasSize(1);
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(error -> assertThat(error).contains("is overloaded"));
    }

    @Test
    void shouldTreatBareIsAsActionWhenNameIsOnlyThePrefix() {

        final FakeSourceMethod method = FakeSourceMethod.of("is", BOOLEAN);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.actions()).singleElement()
            .satisfies(action -> assertThat(action.methodName()).isEqualTo("is"));
    }

    @Test
    void shouldSkipAccessorWhenNameCarriesTheIsPrefix() {

        final FakeSourceMethod method = FakeSourceMethod.of("isActive", BOOLEAN);
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.isEmpty()).isTrue();
    }

    @Test
    void shouldClassifyStaticFactoryWhenAnnotatedStaticMethodReturnsOwningType() {

        final FakeSourceMethod method
            = FakeSourceMethod.of("create", OWNER).asStatic().withAnnotation(FakeSourceAnnotation.of(ACTION_FQN));
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        assertThat(catalog.actions()).singleElement()
            .satisfies(action -> assertThat(action.shape()).isEqualTo(ActionShape.STATIC_FACTORY));
    }

    @Test
    void shouldNotDiscoverUnannotatedStaticMethodAsAction() {

        final FakeSourceMethod factory = FakeSourceMethod.of("builder", OWNER).asStatic();
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(factory));

        final ActionCatalog catalog = SourceActionResolver.resolve(type, new FakeSourceEnvironment());

        // A static method is a factory or helper, not entity state; only an explicit @Action promotes one.
        assertThat(catalog.actions()).isEmpty();
    }

    @Test
    void shouldNormaliseTheDeclaredHttpMethodToUpperCase() {

        final ActionCatalog catalog = resolveWithMethod("patch", new FakeSourceEnvironment());

        assertThat(catalog.actions()).singleElement()
            .satisfies(action -> assertThat(action.httpMethod()).isEqualTo("PATCH"));
    }

    @Test
    void shouldRejectAnHttpMethodTheEndpointCannotBeServedWith() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        resolveWithMethod("TRACE", environment);

        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(error -> assertThat(error).contains("'TRACE'").contains("DELETE, GET, PATCH, POST, PUT"));
    }

    private static ActionCatalog resolveWithMethod(final String verb, final FakeSourceEnvironment environment) {

        final FakeSourceMethod method = FakeSourceMethod.of(REDEEM, OWNER)
            .withAnnotation(FakeSourceAnnotation.of(ACTION_FQN).with("method", verb));
        final FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of(method));

        return SourceActionResolver.resolve(type, environment);
    }
}
