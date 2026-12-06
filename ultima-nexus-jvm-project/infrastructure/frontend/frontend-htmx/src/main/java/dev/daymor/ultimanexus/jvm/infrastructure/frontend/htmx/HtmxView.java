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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.stereotype.Controller;

/**
 * Marks a controller that answers with rendered HTML rather than a response body.
 *
 * <p>
 * Exists because {@code @Controller} cannot tell the two apart: Spring's own
 * {@code @RestController} is meta-annotated with it, so a
 * {@code @ControllerAdvice(annotations = Controller.class)} selects the REST
 * endpoints as well as the pages. That is harmless for a model attribute and
 * actively wrong for an exception handler — it replaces the problem detail an API
 * caller parses with an error page.
 * </p>
 *
 * <p>
 * Spring offers no way to exclude: every {@code @ControllerAdvice} selector is
 * inclusive, ordering between advices is undefined for exception handling, and an
 * advice cannot decline at runtime, because an exception it rethrows is not offered
 * to another advice. So the distinction has to be stated positively, by a marker
 * only the rendered controllers carry.
 * </p>
 *
 * <p>
 * Meta-annotated with {@link Controller}, so a class carrying this is a controller
 * and needs no second annotation.
 * </p>
 *
 * {@snippet :
 * @HtmxView
 * @RequestMapping("/ui/depots")
 * public final class DepotHtmxController {
 *     // Returns view names; never a response body.
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HtmxErrorAdvice
 * @since  0.9.0
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Controller
public @interface HtmxView {

    /**
     * The bean name, passed through to {@link Controller#value()}.
     *
     * @return the suggested bean name, empty for the default.
     */
    String value() default "";
}
