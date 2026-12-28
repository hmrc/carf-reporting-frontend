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

package models

import play.api.i18n.Messages
import play.api.libs.json.*

enum ReportType {
  case TestData
  case NilReport
  case NotificationOfReportingOutsideUk
  case NewInformation
  case AdditionalInformationForExistingReport
  case DeletionOfExistingReport
  case CorrectedInformationForExistingReport
  case DeletedInformationForExistingReport
  case CorrectedAndDeletedInformationForExistingReport
  case ReportableInformationFallback
}

object ReportType {

  implicit val reportTypeFormat: Format[ReportType] = Format(
    Reads {
      case JsString(name) =>
        ReportType.values
          .find(_.toString == name)
          .fold[JsResult[ReportType]](JsError(s"Unknown ReportType: $name"))(JsSuccess(_))
      case _              => JsError("Expected a string for ReportType")
    },
    Writes(reportType => JsString(reportType.toString))
  )

  def fileInformationMessageForReportType(reportType: ReportType)(implicit messages: Messages): String =
    reportType match {
      case TestData                                        => messages("reportType.testData")
      case NilReport                                       => messages("reportType.nilReport")
      case NotificationOfReportingOutsideUk                => messages("reportType.notificationOfReportingOutsideUk")
      case NewInformation                                  => messages("reportType.newInformation")
      case AdditionalInformationForExistingReport          => messages("reportType.additionalInformationForExistingReport")
      case DeletionOfExistingReport                        => messages("reportType.deletionOfExistingReport")
      case CorrectedInformationForExistingReport           => messages("reportType.correctedInformationForExistingReport")
      case DeletedInformationForExistingReport             => messages("reportType.deletedInformationForExistingReport")
      case CorrectedAndDeletedInformationForExistingReport =>
        messages("reportType.correctedAndDeletedInformationForExistingReport")
      case ReportableInformationFallback                   => messages("reportType.reportableInformation")
    }

  def warningMessageForReportType(reportType: ReportType)(implicit messages: Messages): Option[String] =
    reportType match {
      case TestData                                        => Some(messages("reportType.testData.warning"))
      case NotificationOfReportingOutsideUk                =>
        Some(messages("reportType.notificationOfReportingOutsideUk.warning"))
      case DeletionOfExistingReport                        => Some(messages("reportType.deletionOfExistingReport.warning"))
      case CorrectedInformationForExistingReport           =>
        Some(messages("reportType.correctedInformationForExistingReport.warning"))
      case DeletedInformationForExistingReport             =>
        Some(messages("reportType.deletedInformationForExistingReport.warning"))
      case CorrectedAndDeletedInformationForExistingReport =>
        Some(messages("reportType.correctedAndDeletedInformationForExistingReport.warning"))
      case _                                               => None
    }
}

extension (reportType: ReportType) {
  def toFileInformationEnum: String =
    reportType match {
      case ReportType.TestData                                        => "Test data"
      case ReportType.NilReport                                       => "No reportable information"
      case ReportType.NotificationOfReportingOutsideUk                =>
        "Notification that this RCASP elects to report in another country outside the UK"
      case ReportType.NewInformation                                  => "New information"
      case ReportType.AdditionalInformationForExistingReport          => "Additional information for an existing report"
      case ReportType.DeletionOfExistingReport                        => "Deletion of the whole of an existing report"
      case ReportType.CorrectedInformationForExistingReport           => "Corrected information for an existing report"
      case ReportType.DeletedInformationForExistingReport             => "Deletion of selected information from an existing report"
      case ReportType.CorrectedAndDeletedInformationForExistingReport =>
        "Corrected and deleted information for an existing report"
      case ReportType.ReportableInformationFallback                   => "Reportable information"
    }
}
