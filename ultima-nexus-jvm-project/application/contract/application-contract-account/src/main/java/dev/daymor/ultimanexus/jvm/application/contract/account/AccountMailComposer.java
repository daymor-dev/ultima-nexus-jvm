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

/**
 * Words each mail of the account flows: the hook an application implements to change the wording or the language.
 *
 * <p>
 * The module ships an English composer that puts the code in the body. The code travels as text to paste because a
 * native client has no link to open; an application whose users sign in on the web may emit a link instead. The
 * transport is the framework's notification port, not the composer's concern.
 * </p>
 *
 * {@snippet :
 *
 * AccountMailComposer composer = mail -> new ComposedMail("Hello", "Your code: " + mail.code());
 * }
 *
 * @author Malcolm Rozé
 * @see    AccountMail
 * @since  0.9.0
 */
@FunctionalInterface
public interface AccountMailComposer {

    /**
     * Words a mail.
     *
     * @param  mail what the mail is about.
     * @return      the subject and the body.
     */
    ComposedMail compose(AccountMail mail);
}
