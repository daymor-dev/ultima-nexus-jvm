/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.Objects;

/**
 * The subject and the plain-text body of one mail.
 *
 * {@snippet :
 *
 * ComposedMail mail = new ComposedMail("Reset your password", "Your code is ...");
 * }
 *
 * @param  subject  the subject line; it must not contain a line break.
 * @param  textBody the body.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record ComposedMail(String subject, String textBody) {

    /**
     * Canonical constructor enforcing the required components and a subject of one line.
     *
     * @param subject  the subject line.
     * @param textBody the body.
     */
    public ComposedMail {

        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(textBody, "textBody");

        if (subject.indexOf('\n') >= 0 || subject.indexOf('\r') >= 0) {

            throw new IllegalArgumentException("The subject of a mail must be a single line.");
        }
    }
}
