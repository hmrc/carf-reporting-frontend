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
