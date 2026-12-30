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
import controllers.actions.*
import models.ReportType
import models.audit.{FileDetails, FileValidationAuditEvent}
import models.responses.getName
import models.getReportType
import models.toFileInformationEnum
import pages.{ExtractedFileDetailsPage, RcaspDetailsPage, UploadDetailsUserAnswers, UploadIdPage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.AuditService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.CheckYourFileDetailsHelper
import views.html.CheckYourFileDetailsView

import javax.inject.Inject
import scala.concurrent.ExecutionContext

class CheckYourFileDetailsController @Inject() (
    override val messagesApi: MessagesApi,
    identify: IdentifierAction,
    getData: DataRetrievalAction,
    requireData: DataRequiredAction,
    duplicateSubmissionLockAction: DuplicateSubmissionLockAction,
    checkYourFileDetailsHelper: CheckYourFileDetailsHelper,
    auditService: AuditService,
    view: CheckYourFileDetailsView,
    val controllerComponents: MessagesControllerComponents
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(): Action[AnyContent] =
    (identify andThen getData() andThen duplicateSubmissionLockAction andThen requireData) { implicit request =>
      val userAnswers = request.userAnswers

      (
        userAnswers.get(RcaspDetailsPage),
        userAnswers.get(ExtractedFileDetailsPage),
        userAnswers.get(UploadDetailsUserAnswers),
        userAnswers.get(UploadIdPage)
      ).mapN { (rcaspDetails, extractedFileDetails, uploadDetails, uploadId) =>
        val fileDetailsSummaryList = checkYourFileDetailsHelper.fileDetailsSummaryList(extractedFileDetails)

        auditService
          .auditFileValidation(
            FileValidationAuditEvent(
              conversationId = uploadId.value,
              messageRefId = extractedFileDetails.messageRefId,
              validationSuccessful = true,
              fileDetails = Some(
                FileDetails(
                  fileName = uploadDetails.name,
                  CARFID = request.carfId,
                  RCASPID = extractedFileDetails.sendingEntityIn,
                  RCASPName = rcaspDetails.getName,
                  fileInformation = extractedFileDetails.getReportType.toFileInformationEnum
                )
              ),
              errorMessage = None
            )
          )
          .value
          .recover { case e =>
            logger.warn(s"[CheckYourFileDetailsController][onPageLoad] Auditing FileValidation failed: ${e.getMessage}")
            ()
          }

        Ok(view(rcaspDetails.getName, fileDetailsSummaryList))
      }.getOrElse {
        logger.warn(
          "[CheckYourFileDetailsController][onPageLoad] Unable to get RCASP details, ExtractedFileDetails, UploadDetails or UploadId from user answers"
        )
        Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
    }
}
