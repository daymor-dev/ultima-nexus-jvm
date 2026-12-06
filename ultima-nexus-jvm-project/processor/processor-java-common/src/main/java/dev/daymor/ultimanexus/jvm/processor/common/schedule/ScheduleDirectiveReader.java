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

package dev.daymor.ultimanexus.jvm.processor.common.schedule;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads every {@code @Schedule} declaration on a type into neutral
 * {@link ScheduleDirective}s.
 *
 * <p>
 * A schedule may be declared on the type itself or on any of its methods.
 * A declaration that names no schedule takes its name from the annotated
 * method, so an operator always has a stable key to retune the cadence
 * under. Declarations are returned in source order, so the generated
 * registrations are deterministic across builds.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ScheduleDirective
 * @since  0.9.0
 */
public final class ScheduleDirectiveReader {

    /** The fully-qualified name of the {@code @Schedule} annotation. */
    private static final String SCHEDULE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Schedule";

    /** The {@code name} attribute. */
    private static final String NAME_ATTR = "name";

    /** The {@code cron} attribute. */
    private static final String CRON_ATTR = "cron";

    /** The {@code fixedRate} attribute. */
    private static final String FIXED_RATE_ATTR = "fixedRate";

    /** The {@code fixedDelay} attribute. */
    private static final String FIXED_DELAY_ATTR = "fixedDelay";

    /** The {@code initialDelay} attribute. */
    private static final String INITIAL_DELAY_ATTR = "initialDelay";

    /** The {@code zone} attribute. */
    private static final String ZONE_ATTR = "zone";

    /** The cadence value meaning "unset". */
    private static final long UNSET = -1;

    private ScheduleDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads every {@code @Schedule} declared on the methods of a
     * language-neutral declaration.
     *
     * {@snippet :
     *
     * List<ScheduleDirective> directives = ScheduleDirectiveReader.read(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the declarations in source order, possibly empty.
     */
    public static List<ScheduleDirective> read(final SourceType sourceType) {

        final List<ScheduleDirective> directives = new ArrayList<>();

        for (final SourceMethod method: sourceType.methods()) {

            final String methodName = method.simpleName();

            for (final SourceAnnotation annotation: method.annotations()) {

                if (SCHEDULE_FQN.equals(annotation.qualifiedName())) {

                    directives.add(toNeutralDirective(annotation, methodName));
                }
            }
        }
        return List.copyOf(directives);
    }

    private static ScheduleDirective toNeutralDirective(final SourceAnnotation annotation, final String methodName) {

        final String declaredName = annotation.stringValue(NAME_ATTR).orElse("");

        final String name;

        if (declaredName.isEmpty()) {

            name = methodName;
        } else {

            name = declaredName;
        }
        return new ScheduleDirective(methodName, name, annotation.stringValue(CRON_ATTR).orElse(""),
            annotation.longValue(FIXED_RATE_ATTR).orElse(UNSET), annotation.longValue(FIXED_DELAY_ATTR).orElse(UNSET),
            annotation.longValue(INITIAL_DELAY_ATTR).orElse(0L), annotation.stringValue(ZONE_ATTR).orElse(""));
    }
}
