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

package controllers

import cats.syntax.all.*
import config.FrontendAppConfig
import connectors.{SDESConnector, SubmissionDetailsConnector}
import controllers.actions.*
import models.ReportType
import models.audit.{CadxResponseAuditEvent, FileSubmissionAuditEvent}
import models.fileSubmission.{FileStatus, URL}
import models.requests.sdes.{FileName, SubmissionRequest}
import pages.*
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.libs.json.Json
import play.api.mvc.*
import repositories.SessionRepository
import services.AuditService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.SendYourFileView
import models.getReportType

import java.time.Instant
import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class SendYourFileController @Inject() (
    override val messagesApi: MessagesApi,
    identify: IdentifierAction,
    getData: DataRetrievalAction,
    requireData: DataRequiredAction,
    duplicateSubmissionLockAction: DuplicateSubmissionLockAction,
    view: SendYourFileView,
    submissionDetailsConnector: SubmissionDetailsConnector,
    appConfig: FrontendAppConfig,
    sessionRepository: SessionRepository,
    auditService: AuditService,
    val controllerComponents: MessagesControllerComponents,
    sdesConnector: SDESConnector
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(): Action[AnyContent] =
    (identify andThen getData() andThen duplicateSubmissionLockAction andThen requireData) { implicit request =>
      val userAnswers = request.userAnswers

      (userAnswers.get(RcaspDetailsPage), userAnswers.get(ExtractedFileDetailsPage))
        .mapN { (_, extractedFileDetails) =>
          val maybeWarningMessage = ReportType.warningMessageForReportType(extractedFileDetails.getReportType)
          Ok(view(maybeWarningMessage, appConfig.spinnerMaxPollingAttempts))
        }
        .getOrElse {
          logger.warn(
            "[SendYourFileController][onPageLoad] Unable to get RCASP details or ExtractedFileDetails from user answers"
          )
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad().url)
        }
    }

  def onSubmit(): Action[AnyContent] = (identify andThen getData() andThen requireData).async { implicit request =>
    (
      request.userAnswers.get(ExtractedFileDetailsPage),
      request.userAnswers.get(SubscriptionDetailsPage),
      request.userAnswers.get(RcaspDetailsPage),
      request.userAnswers.get(UploadDetailsUserAnswers),
      request.userAnswers.get(UploadIdPage)
    ).mapN { (extractedFileDetails, subscriptionDetails, rcaspDetails, uploadDetails, uploadId) =>
      sdesConnector
        .sendSubmission(
          SubmissionRequest(
            FileName(uploadDetails.name),
            uploadId,
            uploadDetails.size,
            uploadDetails.downloadUrl,
            checksum = uploadDetails.checksum,
            rcaspDetails,
            subscriptionDetails,
            extractedFileDetails
          ),
          request.carfId
        )
        .value
        .flatMap {
          case Right(_)    =>
            for {
              _                  <- auditService
                                      .auditFileSubmission(
                                        FileSubmissionAuditEvent(
                                          conversationId = uploadId.value, // TODO: confirm source
                                          messageRefId = extractedFileDetails.messageRefId,
                                          fileSize = uploadDetails.size.toString,
                                          CARFID = request.carfId,
                                          RCASPID = extractedFileDetails.sendingEntityIn,
                                          fileInformation = extractedFileDetails.getReportType.toString,
                                          submittedDateTime = Instant.now().toString
                                        )
                                      )
                                      .recover { case e =>
                                        logger.warn(
                                          s"[SendYourFileController][onSubmit] Auditing FileSubmission failed: $e"
                                        )
                                        ()
                                      }
                                      .value
              updatedUserAnswers <- Future.fromTry(request.userAnswers.set(DuplicateSubmissionLockPage, true))
              _                  <- sessionRepository.set(updatedUserAnswers)
            } yield Redirect(controllers.routes.StillCheckingYourFileController.onPageLoad())
          case Left(error) =>
            logger.warn(s"[SendYourFileController][onSubmit] Error submitting file to FTS: $error")
            Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
        }
    }.getOrElse {
      logger.warn("[SendYourFileController][onSubmit] Unable to get needed data from user answers")
      Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad().url))
    }
  }

  def getFileStatusAndRedirect: Action[AnyContent] =
    (identify andThen getData() andThen requireData).async { implicit request =>
      request.userAnswers
        .get(UploadIdPage)
        .fold {
          logger.warn("[SendYourFileController][getFileStatusAndRedirect] UploadId not found in user answers")
          Future.successful(InternalServerError)
        } { uploadId =>
          submissionDetailsConnector.getSubmissionDetailsByUploadId(uploadId, request.carfId).value.map {
            case Right(submissionDetails) =>
              val status = submissionDetails.fileStatus match {
                case FileStatus.Pending                => "Pending"
                case FileStatus.Passed                 => "Accepted"
                case FileStatus.Failed                 => "Rejected"
                case FileStatus.VirusFound             => "Rejected"
                case FileStatus.UnprocessableErrorFile => "Rejected"
                case FileStatus.UnexpectedError        => "Unexpected Error"
              }

              if (status != "Pending") {
                auditService
                  .auditCadxResponse(
                    CadxResponseAuditEvent(
                      journeyType = "Fast Journey",
                      conversationId = uploadId.value, //confirm source
                      CARFId = request.carfId,
                      messageRefId = uploadId.value, //confirm source
                      status = status,
                      validationErrors = None
                    )
                  )
                  .value
                  .recover { case e =>
                    logger.warn(
                      s"[SendYourFileController][getFileStatusAndRedirect] Auditing CADXResponse failed: ${e.getMessage}"
                    )
                    ()
                  }
              }

              submissionDetails.fileStatus match {
                case FileStatus.Pending                => NoContent
                case FileStatus.Passed                 =>
                  Ok(Json.toJson(URL(controllers.routes.FileConfirmationController.onPageLoad(uploadId.value).url)))
                case FileStatus.Failed                 =>
                  Ok(Json.toJson(URL(controllers.problem.routes.RulesErrorsController.onPageLoad(uploadId.value).url)))
                case FileStatus.VirusFound             =>
                  Ok(Json.toJson(URL(controllers.problem.routes.VirusFoundController.onPageLoad(uploadId.value).url)))
                case FileStatus.UnprocessableErrorFile =>
                  Ok(
                    Json
                      .toJson(URL(controllers.problem.routes.FileNotAcceptedController.onPageLoad(uploadId.value).url))
                  )
                case FileStatus.UnexpectedError        =>
                  Ok(Json.toJson(URL(controllers.routes.JourneyRecoveryController.onPageLoad().url)))
              }
            case Left(error)              =>
              logger.warn(s"[SendYourFileController][getFileStatusAndRedirect] Error getting file status: $error")
              InternalServerError
          }
        }
    }
}
