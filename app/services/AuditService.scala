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

package services

import models.audit.*
import models.errors.ApiError.InternalServerError
import models.errors.CarfError
import play.api.Logging
import play.api.libs.json.{JsValue, Json}
import types.ResultT
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.audit.http.connector.AuditConnector
import uk.gov.hmrc.play.audit.http.connector.AuditResult.*
import uk.gov.hmrc.play.audit.model.ExtendedDataEvent

import javax.inject.Inject
import scala.concurrent.ExecutionContext
import scala.util.control.NonFatal

class AuditService @Inject() (auditConnector: AuditConnector)(implicit ec: ExecutionContext) extends Logging {

  private val auditSource = "carf-reporting-frontend"

  def auditFileValidation(
      event: FileValidationAuditEvent
  )(implicit hc: HeaderCarrier): ResultT[Unit] =
    sendEvent(convertToExtendedEvent(Json.toJson(event), "FileValidation"), "FileValidation")

  def auditFileSubmission(
      event: FileSubmissionAuditEvent
  )(implicit hc: HeaderCarrier): ResultT[Unit] =
    sendEvent(convertToExtendedEvent(Json.toJson(event), "FileSubmission"), "FileSubmission")

  def auditCadxResponse(
      event: CadxResponseAuditEvent
  )(implicit hc: HeaderCarrier): ResultT[Unit] =
    sendEvent(convertToExtendedEvent(Json.toJson(event), "CADXResponse"), "CADXResponse")

  private def convertToExtendedEvent(detail: JsValue, auditType: String): ExtendedDataEvent =
    ExtendedDataEvent(
      auditSource = auditSource,
      auditType = auditType,
      detail = detail
    )

  private def sendEvent(
      extendedEvent: ExtendedDataEvent,
      eventType: String
  )(implicit hc: HeaderCarrier): ResultT[Unit] =
    ResultT.fromFuture(
      auditConnector
        .sendExtendedEvent(extendedEvent)
        .map {
          case Success         =>
            logger.debug(s"[AuditService][sendEvent] Successfully sent reporting audit event for $eventType")
            Right[CarfError, Unit](())
          case Disabled        =>
            logger.error(
              s"[AuditService][sendEvent] Failed to audit reporting for $eventType - Disabled result returned"
            )
            Left[CarfError, Unit](InternalServerError)
          case Failure(msg, _) =>
            logger.error(s"[AuditService][sendEvent] Failed to audit reporting for $eventType with message $msg")
            Left[CarfError, Unit](InternalServerError)
        }
        .recover {
          case e if NonFatal(e) =>
            logger.error(s"[AuditService][sendEvent] Failed to audit reporting for $eventType", e)
            Left[CarfError, Unit](InternalServerError)
        }
    )
}
