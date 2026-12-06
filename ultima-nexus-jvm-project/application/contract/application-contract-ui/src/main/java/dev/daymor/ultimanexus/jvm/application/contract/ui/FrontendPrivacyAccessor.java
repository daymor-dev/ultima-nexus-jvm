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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

/**
 * How a generated privacy-admin view reaches a data subject's data.
 *
 * <p>
 * The seam between the rendered page and whatever answers the two rights.
 * A {@code SERVICE}-bound accessor calls the in-process subject-data port; a
 * {@code CLIENT}-bound one calls the generated typed client over HTTP. Both
 * return the same neutral rows, so the Vaadin page and the htmx fragment
 * render identically whichever binding the application uses.
 * </p>
 *
 * <p>
 * The view model is deliberately flat text rather than the export record
 * itself: a page shows what was held and what was removed, and giving it the
 * typed contract would couple every renderer to the privacy module.
 * </p>
 *
 * {@snippet :
 * @Component
 * public class CustomerPrivacyAccessor implements FrontendPrivacyAccessor {
 *
 *     @Override
 *     public List<SubjectRowView> findSubjectData(String subjectId) {
 *
 *         return port.export(SubjectRef.of("Customer", subjectId)).records().stream().map(this::toRow).toList();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectRowView
 * @since  0.9.0
 */
@FunctionalInterface
public interface FrontendPrivacyAccessor {

    /**
     * Returns everything held about the subject, as rows a page can render.
     *
     * @param  subjectId the data subject's identifier, never {@code null}.
     * @return           the rows, never {@code null}; empty when the
     *                   application holds nothing about the subject.
     */
    List<SubjectRowView> findSubjectData(String subjectId);
}
