/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package models.audit

import play.api.libs.json.{Json, OFormat}

case class CadxResponseAuditEvent(
    journeyType: String,
    conversationId: String,
    CARFId: String,
    messageRefId: String,
    status: String,
    validationErrors: Option[ValidationErrors]
)

object CadxResponseAuditEvent {
  implicit val format: OFormat[CadxResponseAuditEvent] = Json.format[CadxResponseAuditEvent]
}

case class ValidationErrors(
    recordError: Option[Seq[RecordError]],
    fileError: Option[Seq[FileError]]
)

object ValidationErrors {
  implicit val format: OFormat[ValidationErrors] = Json.format[ValidationErrors]
}

case class RecordError(
    code: String,
    details: Option[String],
    docRefIDInError: Option[Seq[String]]
)

object RecordError {
  implicit val format: OFormat[RecordError] = Json.format[RecordError]
}

case class FileError(
    code: String,
    details: Option[String]
)

object FileError {
  implicit val format: OFormat[FileError] = Json.format[FileError]
}
