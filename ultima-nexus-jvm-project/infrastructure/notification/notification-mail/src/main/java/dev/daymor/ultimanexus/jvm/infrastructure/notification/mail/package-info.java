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

/**
 * The mail notification backend.
 *
 * <p>
 * Fulfils the vendor-neutral notification port for the mail channel by
 * mapping the neutral notification onto a MIME message and handing it to
 * the application's configured mail transport. Mail is the richest
 * channel, so this backend is the one that carries a subject, an
 * alternative text and HTML body, and real file attachments; the caller
 * still sees only the neutral contract, and no mail type escapes this
 * package.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.notification.mail;

import org.jspecify.annotations.NullMarked;
