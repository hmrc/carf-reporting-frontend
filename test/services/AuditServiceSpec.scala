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

import base.SpecBase
import common.TestData
import models.audit.*
import models.errors.ApiError.InternalServerError
import models.getReportType
import models.toFileInformationEnum
import org.mockito.ArgumentMatchers.{any, argThat}
import org.mockito.Mockito.{reset, times, verify, when}
import play.api.libs.json.Json
import uk.gov.hmrc.play.audit.http.connector.AuditConnector
import uk.gov.hmrc.play.audit.http.connector.AuditResult.{Disabled, Failure, Success}

import scala.concurrent.Future

class AuditServiceSpec extends SpecBase with TestData {

  private val mockAuditConnector = mock[AuditConnector]
  private val service            = new AuditService(mockAuditConnector)

  override def beforeEach(): Unit = {
    reset(mockAuditConnector)
    super.beforeEach()
  }

  private val fileValidationEvent = FileValidationAuditEvent(
    conversationId = testUploadId.value,
    messageRefId = extractedFileDetailsTestData.messageRefId,
    validationSuccessful = true,
    fileDetails = Some(
      FileDetails(
        fileName = testFileName,
        CARFID = testCarfId,
        RCASPID = extractedFileDetailsTestData.sendingEntityIn,
        RCASPName = testRcaspName,
        fileInformation = extractedFileDetailsTestData.getReportType.toFileInformationEnum
      )
    ),
    errorMessage = None
  )

  private val fileSubmissionEvent = FileSubmissionAuditEvent(
    conversationId = testUploadId.value,
    messageRefId = extractedFileDetailsTestData.messageRefId,
    fileSize = testFileSize.toString,
    CARFID = testCarfId,
    RCASPID = extractedFileDetailsTestData.sendingEntityIn,
    fileInformation = extractedFileDetailsTestData.getReportType.toFileInformationEnum,
    submittedDateTime = "2026-01-01T00:00:00Z"
  )

  private val cadxResponseEvent = CadxResponseAuditEvent(
    journeyType = "Fast Journey",
    conversationId = testUploadId.value,
    CARFId = testCarfId,
    messageRefId = extractedFileDetailsTestData.messageRefId,
    status = "Accepted",
    validationErrors = None
  )

  "AuditService" - {

    "auditFileValidation" - {

      "should send the event and return success" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Success))

        val result = service.auditFileValidation(fileValidationEvent).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          argThat(event =>
            event.auditSource == "carf-reporting-frontend" &&
              event.auditType == "FileValidation" &&
              event.detail == Json.toJson(fileValidationEvent)
          )
        )(any(), any())
      }

      "should return InternalServerError when Disabled is returned" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Disabled))

        val result = service.auditFileValidation(fileValidationEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return InternalServerError when Failure is returned" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Failure("uh oh")))

        val result = service.auditFileValidation(fileValidationEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return InternalServerError when future fails" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.failed(new Exception("uh oh")))

        val result = service.auditFileValidation(fileValidationEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }
    }

    "auditFileSubmission" - {

      "should send the event and return success" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Success))

        val result = service.auditFileSubmission(fileSubmissionEvent).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          argThat(event =>
            event.auditSource == "carf-reporting-frontend" &&
              event.auditType == "FileSubmission" &&
              event.detail == Json.toJson(fileSubmissionEvent)
          )
        )(any(), any())
      }

      "should return InternalServerError when Disabled is returned" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Disabled))

        val result = service.auditFileSubmission(fileSubmissionEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return InternalServerError when Failure is returned" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Failure("uh oh")))

        val result = service.auditFileSubmission(fileSubmissionEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return InternalServerError when future fails" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.failed(new Exception("uh oh")))

        val result = service.auditFileSubmission(fileSubmissionEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }
    }

    "auditCadxResponse" - {

      "should send the event and return success" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Success))

        val result = service.auditCadxResponse(cadxResponseEvent).value.futureValue

        result mustBe Right(())

        verify(mockAuditConnector, times(1)).sendExtendedEvent(
          argThat(event =>
            event.auditSource == "carf-reporting-frontend" &&
              event.auditType == "CADXResponse" &&
              event.detail == Json.toJson(cadxResponseEvent)
          )
        )(any(), any())
      }

      "should return InternalServerError when Disabled is returned" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Disabled))

        val result = service.auditCadxResponse(cadxResponseEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return InternalServerError when Failure is returned" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.successful(Failure("uh oh")))

        val result = service.auditCadxResponse(cadxResponseEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }

      "should return InternalServerError when future fails" in {
        when(mockAuditConnector.sendExtendedEvent(any())(any(), any()))
          .thenReturn(Future.failed(new Exception("uh oh")))

        val result = service.auditCadxResponse(cadxResponseEvent).value.futureValue

        result mustBe Left(InternalServerError)
      }
    }
  }
}
