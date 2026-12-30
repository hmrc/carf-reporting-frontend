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

import base.SpecBase
import config.FrontendAppConfig
import connectors.{SDESConnector, SubmissionDetailsConnector}
import models.audit.{CadxResponseAuditEvent, FileSubmissionAuditEvent}
import models.errors.ApiError.InternalServerError
import models.fileSubmission.URL
import models.getReportType
import models.requests.sdes.{FileName, SubmissionRequest}
import models.toFileInformationEnum
import org.mockito.ArgumentMatchers.{any, argThat, eq as eqTo}
import org.mockito.Mockito.{reset, times, verify, when}
import pages.*
import play.api.inject.bind
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.AuditService
import types.ResultT
import views.html.SendYourFileView

import scala.concurrent.Future

class SendYourFileControllerSpec extends SpecBase {

  val mockAppConfig: FrontendAppConfig                           = mock[FrontendAppConfig]
  val mockSDESConnector: SDESConnector                           = mock[SDESConnector]
  val mockSubmissionDetailsConnector: SubmissionDetailsConnector = mock[SubmissionDetailsConnector]
  val mockAuditService: AuditService                             = mock[AuditService]

  lazy val sendYourFileRoute: String       = routes.SendYourFileController.onPageLoad().url
  lazy val sendYourFileStatusRoute: String = routes.SendYourFileController.getFileStatusAndRedirect.url

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockSDESConnector, mockSubmissionDetailsConnector, mockAuditService)
  }

  "SendYourFile Controller" - {

    ".onPageLoad" - {
      when(mockAppConfig.spinnerMaxPollingAttempts) thenReturn 10
      when(mockAppConfig.feedbackUrl(any())) thenReturn "feedbackUrl"

      "must return OK and the correct view with warning text" in {
        val userAnswers = emptyUserAnswers
          .withPage(ExtractedFileDetailsPage, extractedFileDetailsTestData)
          .withPage(RcaspDetailsPage, organisationRegisteredBusinessRcaspDetails)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[FrontendAppConfig].toInstance(mockAppConfig),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileRoute)
          val result  = route(application, request).value

          val view = application.injector.instanceOf[SendYourFileView]

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(
            Some("We cannot complete all checks on test data or accept the file."),
            maxPollingAttempts = 10
          )(request, messages(application)).toString
        }
      }

      "must return OK and the correct view without warning text" in {
        val userAnswers = emptyUserAnswers
          .withPage(ExtractedFileDetailsPage, extractedFileDetailsNilReport)
          .withPage(RcaspDetailsPage, organisationRegisteredBusinessRcaspDetails)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[FrontendAppConfig].toInstance(mockAppConfig),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileRoute)
          val result  = route(application, request).value

          val view = application.injector.instanceOf[SendYourFileView]

          status(result)          mustEqual OK
          contentAsString(result) mustEqual view(None, maxPollingAttempts = 10)(request, messages(application)).toString
        }
      }

      "must redirect to Journey Recovery when RcaspDetails is missing from user answers" in {
        val userAnswers = emptyUserAnswers.withPage(ExtractedFileDetailsPage, extractedFileDetailsNilReport)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[FrontendAppConfig].toInstance(mockAppConfig),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery when ExtractedFileDetails is missing from user answers" in {
        val userAnswers = emptyUserAnswers.withPage(RcaspDetailsPage, organisationRegisteredBusinessRcaspDetails)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[FrontendAppConfig].toInstance(mockAppConfig),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery when RcaspDetails and ExtractedFileDetails are missing from user answers" in {
        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[FrontendAppConfig].toInstance(mockAppConfig),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }

      "must redirect to Journey Recovery when user answers do not exist" in {
        val application = applicationBuilder(userAnswers = None)
          .overrides(
            bind[FrontendAppConfig].toInstance(mockAppConfig),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
        }
      }
    }

    ".onSubmit" - {
      "must submit to FTS, audit FileSubmission and redirect to StillCheckingYourFileController" in {
        val expectedSubmissionRequest = SubmissionRequest(
          FileName(uploadDetailsUserAnswers.name),
          testUploadId,
          uploadDetailsUserAnswers.size,
          uploadDetailsUserAnswers.downloadUrl,
          checksum = uploadDetailsUserAnswers.checksum,
          organisationStandardRcaspDetails,
          displaySubscriptionDetailsOrg,
          extractedFileDetailsTestData
        )

        when(
          mockSDESConnector.sendSubmission(
            argThat((req: SubmissionRequest) =>
              req.fileName == expectedSubmissionRequest.fileName &&
                req.uploadId == expectedSubmissionRequest.uploadId &&
                req.fileSize == expectedSubmissionRequest.fileSize &&
                req.documentUrl == expectedSubmissionRequest.documentUrl &&
                req.checksum == expectedSubmissionRequest.checksum &&
                req.rcaspDetails == expectedSubmissionRequest.rcaspDetails &&
                req.subscriptionDetails == expectedSubmissionRequest.subscriptionDetails &&
                req.extractedFileDetails == expectedSubmissionRequest.extractedFileDetails
            ),
            eqTo(testCarfId)
          )(any(), any())
        ).thenReturn(ResultT.fromValue(()))

        when(mockAuditService.auditFileSubmission(any())(any())).thenReturn(ResultT.fromValue(()))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

        val userAnswers = emptyUserAnswers
          .withPage(ExtractedFileDetailsPage, extractedFileDetailsTestData)
          .withPage(SubscriptionDetailsPage, displaySubscriptionDetailsOrg)
          .withPage(RcaspDetailsPage, organisationStandardRcaspDetails)
          .withPage(UploadDetailsUserAnswers, uploadDetailsUserAnswers)
          .withPage(UploadIdPage, testUploadId)

        val application =
          applicationBuilder(userAnswers = Some(userAnswers))
            .overrides(
              bind[SDESConnector].toInstance(mockSDESConnector),
              bind[AuditService].toInstance(mockAuditService)
            )
            .build()

        running(application) {
          val request = FakeRequest(POST, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.StillCheckingYourFileController.onPageLoad().url

          verify(mockSDESConnector, times(1)).sendSubmission(
            argThat((req: SubmissionRequest) =>
              req.fileName == expectedSubmissionRequest.fileName &&
                req.uploadId == expectedSubmissionRequest.uploadId &&
                req.fileSize == expectedSubmissionRequest.fileSize &&
                req.documentUrl == expectedSubmissionRequest.documentUrl &&
                req.checksum == expectedSubmissionRequest.checksum &&
                req.rcaspDetails == expectedSubmissionRequest.rcaspDetails &&
                req.subscriptionDetails == expectedSubmissionRequest.subscriptionDetails &&
                req.extractedFileDetails == expectedSubmissionRequest.extractedFileDetails
            ),
            eqTo(testCarfId)
          )(any(), any())

          verify(mockSessionRepository, times(1)).set(argThat(_.get(DuplicateSubmissionLockPage).contains(true)))

          verify(mockAuditService, times(1)).auditFileSubmission(
            argThat(event =>
              event.conversationId == testUploadId.value &&
                event.messageRefId == extractedFileDetailsTestData.messageRefId &&
                event.fileSize == uploadDetailsUserAnswers.size.toString &&
                event.CARFID == testCarfId &&
                event.RCASPID == extractedFileDetailsTestData.sendingEntityIn &&
                event.fileInformation == extractedFileDetailsTestData.getReportType.toFileInformationEnum
            )
          )(any())
        }
      }

      "must redirect to Journey recovery when the SDES call fails and not audit" in {
        when(mockSDESConnector.sendSubmission(any(), any())(any(), any()))
          .thenReturn(ResultT.fromError(InternalServerError))

        val userAnswers = emptyUserAnswers
          .withPage(ExtractedFileDetailsPage, extractedFileDetailsTestData)
          .withPage(SubscriptionDetailsPage, displaySubscriptionDetailsOrg)
          .withPage(RcaspDetailsPage, organisationStandardRcaspDetails)
          .withPage(UploadDetailsUserAnswers, uploadDetailsUserAnswers)
          .withPage(UploadIdPage, testUploadId)

        val application =
          applicationBuilder(userAnswers = Some(userAnswers))
            .overrides(
              bind[SDESConnector].toInstance(mockSDESConnector),
              bind[AuditService].toInstance(mockAuditService)
            )
            .build()

        running(application) {
          val request = FakeRequest(POST, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
          verify(mockSDESConnector, times(1)).sendSubmission(any(), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(0)).auditFileSubmission(any())(any())
        }
      }

      "must redirect to Journey Recovery when ExtractedFileDetails is missing from user answers" in {
        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[SDESConnector].toInstance(mockSDESConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
          verify(mockSDESConnector, times(0)).sendSubmission(any(), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(0)).auditFileSubmission(any())(any())
        }
      }

      "must redirect to Journey Recovery when user answers do not exist" in {
        val application = applicationBuilder(userAnswers = None)
          .overrides(
            bind[SDESConnector].toInstance(mockSDESConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, sendYourFileRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
          verify(mockSDESConnector, times(0)).sendSubmission(any(), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(0)).auditFileSubmission(any())(any())
        }
      }
    }

    ".getFileStatusAndRedirect" - {
      "must return NoContent when file status is Pending and not audit" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromValue(submissionDetailsPending))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result) mustEqual NO_CONTENT

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(0)).auditCadxResponse(any())(any())
        }
      }

      "must return OK with url to file confirmation page when file status is Passed and audit Accepted" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromValue(orgSubmissionDetailsPassed))
        when(mockAuditService.auditCadxResponse(any())(any())).thenReturn(ResultT.fromValue(()))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result)        mustEqual OK
          contentAsJson(result) mustEqual Json.toJson(
            URL(controllers.routes.FileConfirmationController.onPageLoad(testUploadId.value).url)
          )

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(1)).auditCadxResponse(
            argThat(event =>
              event.conversationId == testUploadId.value &&
                event.CARFId == testCarfId &&
                event.messageRefId == orgSubmissionDetailsPassed.extractedFileDetails.messageRefId &&
                event.status == "Accepted"
            )
          )(any())
        }
      }

      "must return OK with url to rules errors page when file status is Failed and audit Rejected" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromValue(submissionDetailsFailed))
        when(mockAuditService.auditCadxResponse(any())(any())).thenReturn(ResultT.fromValue(()))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result)        mustEqual OK
          contentAsJson(result) mustEqual Json.toJson(
            URL(controllers.problem.routes.RulesErrorsController.onPageLoad(testUploadId.value).url)
          )

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(1)).auditCadxResponse(
            argThat(event =>
              event.conversationId == testUploadId.value &&
                event.CARFId == testCarfId &&
                event.messageRefId == submissionDetailsFailed.extractedFileDetails.messageRefId &&
                event.status == "Rejected"
            )
          )(any())
        }
      }

      "must return OK with url to virus found page when file status is VirusFound and audit Rejected" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromValue(submissionDetailsVirus))
        when(mockAuditService.auditCadxResponse(any())(any())).thenReturn(ResultT.fromValue(()))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result)        mustEqual OK
          contentAsJson(result) mustEqual Json.toJson(
            URL(controllers.problem.routes.VirusFoundController.onPageLoad(testUploadId.value).url)
          )

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(1)).auditCadxResponse(
            argThat(event =>
              event.conversationId == testUploadId.value &&
                event.CARFId == testCarfId &&
                event.messageRefId == submissionDetailsVirus.extractedFileDetails.messageRefId &&
                event.status == "Rejected"
            )
          )(any())
        }
      }

      "must return OK with url to file-not-accepted when file status is UnprocessableErrorFile and audit Rejected" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromValue(submissionDetailsUnprocessableErrorFile))
        when(mockAuditService.auditCadxResponse(any())(any())).thenReturn(ResultT.fromValue(()))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result)        mustEqual OK
          contentAsJson(result) mustEqual Json.toJson(
            URL(controllers.problem.routes.FileNotAcceptedController.onPageLoad(testUploadId.value).url)
          )

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(1)).auditCadxResponse(
            argThat(event =>
              event.conversationId == testUploadId.value &&
                event.CARFId == testCarfId &&
                event.messageRefId == submissionDetailsUnprocessableErrorFile.extractedFileDetails.messageRefId &&
                event.status == "Rejected"
            )
          )(any())
        }
      }

      "must return OK with url to journey recovery when file status is UnexpectedError and audit Unexpected Error" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromValue(submissionDetailsUnexpectedError))
        when(mockAuditService.auditCadxResponse(any())(any())).thenReturn(ResultT.fromValue(()))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result)        mustEqual OK
          contentAsJson(result) mustEqual Json.toJson(
            URL(controllers.routes.JourneyRecoveryController.onPageLoad().url)
          )

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(1)).auditCadxResponse(
            argThat(event =>
              event.conversationId == testUploadId.value &&
                event.CARFId == testCarfId &&
                event.messageRefId == submissionDetailsUnexpectedError.extractedFileDetails.messageRefId &&
                event.status == "Unexpected Error"
            )
          )(any())
        }
      }

      "must return InternalServerError when SubmissionDetailsConnector returns an error" in {
        when(mockSubmissionDetailsConnector.getSubmissionDetailsByUploadId(any(), any())(any(), any()))
          .thenReturn(ResultT.fromError(InternalServerError))

        val userAnswers = emptyUserAnswers.withPage(UploadIdPage, testUploadId)

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result) mustEqual INTERNAL_SERVER_ERROR

          verify(mockSubmissionDetailsConnector, times(1))
            .getSubmissionDetailsByUploadId(eqTo(testUploadId), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(0)).auditCadxResponse(any())(any())
        }
      }

      "must return InternalServerError when UploadId is missing from user answers" in {
        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result) mustEqual INTERNAL_SERVER_ERROR

          verify(mockSubmissionDetailsConnector, times(0))
            .getSubmissionDetailsByUploadId(any(), eqTo(testCarfId))(any(), any())
          verify(mockAuditService, times(0)).auditCadxResponse(any())(any())
        }
      }

      "must redirect to Journey Recovery when user answers do not exist" in {
        val application = applicationBuilder(userAnswers = None)
          .overrides(
            bind[SubmissionDetailsConnector].toInstance(mockSubmissionDetailsConnector),
            bind[AuditService].toInstance(mockAuditService)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, sendYourFileStatusRoute)
          val result  = route(application, request).value

          status(result)                 mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
          verify(mockAuditService, times(0)).auditCadxResponse(any())(any())
        }
      }
    }
  }
}
