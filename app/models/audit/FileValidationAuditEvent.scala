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

case class FileValidationAuditEvent(
    conversationId: String,
    messageRefId: String,
    validationSuccessful: Boolean,
    fileDetails: Option[FileDetails],
    errorMessage: Option[Seq[ValidationError]]
)

object FileValidationAuditEvent {
  implicit val format: OFormat[FileValidationAuditEvent] = Json.format[FileValidationAuditEvent]
}

case class FileDetails(
    fileName: String,
    CARFID: String,
    RCASPID: String,
    RCASPName: String,
    fileInformation: String
)

object FileDetails {
  implicit val format: OFormat[FileDetails] = Json.format[FileDetails]
}

case class ValidationError(
    line: Int,
    message: String
)

object ValidationError {
  implicit val format: OFormat[ValidationError] = Json.format[ValidationError]
}
