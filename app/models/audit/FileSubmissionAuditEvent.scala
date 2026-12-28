package models.audit

import play.api.libs.json.{Json, OFormat}

case class FileSubmissionAuditEvent(
    conversationId: String,
    messageRefId: String,
    fileSize: String,
    CARFID: String,
    RCASPID: String,
    fileInformation: String,
    submittedDateTime: String
)

object FileSubmissionAuditEvent {
  implicit val format: OFormat[FileSubmissionAuditEvent] = Json.format[FileSubmissionAuditEvent]
}
