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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Shapes the detail view of an entity's generated frontend.
 *
 * <p>
 * Without it the generated detail page shows every displayable field in
 * declaration order. {@code @DetailView} states which fields matter and in what
 * order, and every renderer derives its own detail page from it — the Vaadin
 * view, the htmx fragment, and the Compose screen all read the same
 * declaration.
 * </p>
 *
 * <p>
 * Naming a field the entity does not declare is an error rather than a silently
 * missing row.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateFrontend
 * @DetailView(fields = {
 *     "title", "body"
 * })
 * public record BlogPost(@Nullable UUID id, String title, String body, Status status) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateFrontend
 * @see    ListView
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface DetailView {

    /**
     * The fields shown, in the order given. Defaults to an empty array, which
     * shows every displayable field in declaration order.
     *
     * @return the shown field names.
     */
    String[] fields() default {};
}
