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
