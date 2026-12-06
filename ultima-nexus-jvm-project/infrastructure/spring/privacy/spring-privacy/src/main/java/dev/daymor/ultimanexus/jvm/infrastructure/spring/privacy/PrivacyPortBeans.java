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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

/**
 * The bean names the privacy stack registers its ports under.
 *
 * <p>
 * Naming the raw ports lets a later configuration wrap them — the way the
 * disclosing port wraps the raw reader — without the wrapper becoming a
 * second candidate for the same injection point.
 * </p>
 *
 * {@snippet :
 *
 * @Bean(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT)
 * public SubjectDataPort rawSubjectDataPort() {
 *
 *     return new SubjectErasureOrchestrator(contributions, holds, keys, trails, security, clock);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PrivacyPortBeans {

    /** The bean name of the undisclosed blocking subject-data port. */
    public static final String RAW_SUBJECT_DATA_PORT = "ultimaNexusRawSubjectDataPort";

    /** The bean name of the undisclosed reactive subject-data port. */
    public static final String RAW_REACTIVE_SUBJECT_DATA_PORT = "ultimaNexusRawReactiveSubjectDataPort";

    private PrivacyPortBeans() {

        // Not instantiable
    }
}
