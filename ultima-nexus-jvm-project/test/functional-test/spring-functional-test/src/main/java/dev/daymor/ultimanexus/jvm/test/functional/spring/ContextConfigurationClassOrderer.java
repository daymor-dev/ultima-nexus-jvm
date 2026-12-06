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

package dev.daymor.ultimanexus.jvm.test.functional.spring;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.ClassDescriptor;
import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.ClassOrdererContext;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.BootstrapUtils;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Runs test classes that share a Spring application context one after another.
 *
 * <p>
 * The TestContext framework caches a context per distinct configuration, but its cache is bounded — this
 * module keeps at most four alive, so one test JVM can serve a whole suite. When classes run in the
 * engine's default order, two classes with the same configuration are often separated by several others,
 * the shared context is evicted in between, and the second class boots it again. Ordering the classes so
 * that each configuration's classes run together means a context is built once and closed once, whatever
 * the cache size.
 * </p>
 *
 * <p>
 * The key is the {@code MergedContextConfiguration} Spring itself caches contexts under, so two classes
 * are grouped exactly when Spring would share their context. Configurations keep the order in which their
 * first class would have run, and classes keep their order inside a configuration. Classes without the
 * Spring extension form one group of their own.
 * </p>
 *
 * {@snippet lang="kotlin" :
 * tasks.named<Test>("functionalTest") {
 *     systemProperty("junit.jupiter.testclass.order.default",
 *         "dev.daymor.ultimanexus.jvm.test.functional.spring.ContextConfigurationClassOrderer")
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    <a href="https://github.com/spring-projects/spring-framework/issues/32289">spring-framework#32289</a>
 * @since  0.9.0
 */
public final class ContextConfigurationClassOrderer implements ClassOrderer {

    /** The group key of every class that boots no Spring context. */
    private static final Object WITHOUT_CONTEXT = new Object();

    @Override
    public void orderClasses(final ClassOrdererContext context) {

        final List<? extends ClassDescriptor> classes = context.getClassDescriptors();
        final Map<ClassDescriptor, Integer> groupOf = new HashMap<>();
        final Map<Object, Integer> firstPositionOf = new HashMap<>();

        for (final ClassDescriptor descriptor: classes) {

            final Integer group
                = firstPositionOf.computeIfAbsent(contextKey(descriptor), key -> firstPositionOf.size());
            groupOf.put(descriptor, group);
        }

        classes.sort(Comparator.comparingInt(groupOf::get));
    }

    private static Object contextKey(final ClassDescriptor descriptor) {

        if (!usesSpringExtension(descriptor)) {

            return WITHOUT_CONTEXT;
        }

        try {

            return BootstrapUtils.resolveTestContextBootstrapper(descriptor.getTestClass())
                .buildMergedContextConfiguration();
        } catch (final IllegalStateException misconfigured) {

            // Ordering is only an optimisation: a class whose configuration cannot even be resolved runs
            // on its own, where Spring reports the same error against that class alone.
            return descriptor;
        }
    }

    private static boolean usesSpringExtension(final ClassDescriptor descriptor) {

        return descriptor.findRepeatableAnnotations(ExtendWith.class)
            .stream()
            .anyMatch(extendWith -> Arrays.asList(extendWith.value()).contains(SpringExtension.class));
    }
}
