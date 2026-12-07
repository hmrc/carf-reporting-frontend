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

package common

import generators.Generators
import models.*
import models.DocTypeIndic.*
import models.ReportType.*
import models.MessageTypeIndic.*
import models.errors.{BusinessRuleValidationErrors, FileError, RecordError, XmlError}
import models.fileSubmission.FileStatus.Passed
import models.fileSubmission.{DetailsOfFilesSent, FileStatus, SubmissionDetails, SubmissionHistoryPassed}
import models.requests.sdes.{FileName, SubmissionRequest}
import models.responses.*
import models.upscan.*
import models.upscan.UploadStatus.*
import uk.gov.hmrc.govukfrontend.views.Aliases.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.{Key, SummaryList, SummaryListRow}
import viewmodels.govuk.all.{ActionItemViewModel, FluentActionItem, SummaryListRowViewModel, ValueViewModel}

import java.time.temporal.ChronoUnit
import java.time.{Clock, Instant, LocalDateTime, ZoneId}

trait TestData extends Generators {

  val userAnswersId: String  = "id"
  val testInternalId: String = "12345"
  val testCarfId: String     = "XE0000123456789"

  private val utcZoneId = "UTC"
  val clock: Clock      = Clock.fixed(Instant.parse("2020-05-20T12:34:56.789Z"), ZoneId.of(utcZoneId))

  def emptyUserAnswers: UserAnswers =
    UserAnswers(id = userAnswersId, lastUpdated = Instant.now(clock))

  val testUploadId  = UploadId("123456")
  val testReference = Reference("11370e18-6e24-453e-b45a-76d3e32ea33d")

  val testFileName    = "test.xml"
  val testDownloadUrl = "https://bucketName.s3.eu-west-2.amazonaws.com?1235676"
  val testFileSize    = 987L
  val testChecksum    = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

  val postTarget = "http://localhost:9570/upscan/upload-proxy"

  val upscanInitiateResponse = UpscanInitiateResponse(
    testReference,
    postTarget,
    formFields = Map("formKey" -> "formValue")
  )

  val uploadedSuccessfully: UploadStatus.UploadedSuccessfully =
    UploadedSuccessfully(
      name = testFileName,
      downloadUrl = testDownloadUrl,
      size = testFileSize,
      checksum = testChecksum
    )

  val uploadRejected: UploadStatus.UploadRejected =
    UploadRejected(
      ErrorDetails(
        failureReason = "REJECTED",
        message = "Error message"
      )
    )

  val xmlFewErrors: Seq[XmlError] = Seq(
    XmlError(4, "SendingEntityIN value must be the RCASP ID of the reporting cryptoasset service provider"),
    XmlError(6, "Value is missing between ReceivingCountry element tags"),
    XmlError(
      10,
      """<p class="govuk-body govuk-!-margin-bottom-1">MessageRefId element must be from 26 to 100 characters. It must also match the file name and include the following in the order referenced:</p>
          |<ul class="govuk-list govuk-list--bullet">
          |  <li>&lsquo;GB&rsquo;</li>
          |  <li>the same value as the year in the MessageSpec ReportingPeriod in the format &lsquo;YYYY&rsquo;</li>
          |  <li>&lsquo;GB&rsquo;</li>
          |  <li>a hyphen (-)</li>
          |  <li>the 15-character RCASP ID from the MessageSpec SendingEntityIN</li>
          |  <li>a hyphen (-)</li>
          |  <li>1 to 75 characters of your choice to make the ID unique</li>
          |</ul>
          |<p class="govuk-body govuk-!-margin-bottom-0">MessageRefId must also not include less than signs (<), greater than signs (>), colons (:), straight double quotes ("), apostrophes ('), ampersands (&amp;), forward slashes (/), backslashes (\), vertical bars (|), question marks (?) or asterisks (*).</p>
          |""".stripMargin
    ),
    XmlError(
      12,
      """<p class="govuk-body govuk-!-margin-bottom-1">ReportingPeriod value must:</p>
          |<ul class="govuk-list govuk-list--bullet">
          |  <li>be in the format YYYY-MM-DD</li>
          |  <li>be between 2026 and the end of the current year</li>
          |  <li>include 31 as the day and 12 as the month</li>
          |</ul>
          |<p class="govuk-body govuk-!-margin-bottom-0">For example, 2026-12-31.</p>
          |""".stripMargin
    ),
    XmlError(15, "RCASP must contain either Entity or Individual"),
    XmlError(26, "Value is missing between optional Street element tags"),
    XmlError(36, "OtherNexus ResCountryCode attribute must contain an ISO country code"),
    XmlError(
      41,
      """<p class="govuk-body govuk-!-margin-bottom-1">DocRefId element must be from 28 to 164 characters and include the following in the order referenced:</p>
          |<ul class="govuk-list govuk-list--bullet">
          |  <li>the same value as the MessageRefId for this submission</li>
          |  <li>a hyphen (-)</li>
          |  <li>1 to 63 characters of your choice to make the ID unique</li>
          |</ul>
          |<p class="govuk-body govuk-!-margin-bottom-0">For an OECD0 file, the DocRefId must match the previous submission.</p>
          |""".stripMargin
    ),
    XmlError(120, "Amount element must have 2 decimal places. The amount must be 0 or more than 0"),
    XmlError(260, "RelevantTransactions section is missing")
  )

  val xmlManyErrors: Seq[XmlError] = (1 to 101).map { i =>
    XmlError(i, s"Sample schema error for testing purposes, line $i")
  }

  val testMessageRefId =
    "GB2026GB-CARF01234567890-Cryptoasset-Reporting-Framework-XML-Report_for_2026_My-Company-Limited_0001"
  val testRcaspId      = "ZMCAR0123456787"
  val testRcaspName    = "Timmy's Turtles"

  val testTradingName = "Trading Name"
  val testFirstName   = "Nemona"
  val testLastName    = "Champion"
  val testContactName = s"$testFirstName $testLastName"
  val testEmail       = "john.doe@example.com"
  val testRcaspEmail  = "rcasp.primary@example.com"
  val testPhone       = "07123456789"

  val organisationRegisteredBusinessRcaspDetails =
    OrganisationRcaspDetailsRcaspUser(
      RCASPID = testRcaspId,
      IsRCASPUser = true,
      RCASPName = testRcaspName
    )

  val organisationStandardRcaspDetails =
    OrganisationRcaspDetailsStandard(
      RCASPID = "ZMCAR0123456786",
      IsRCASPUser = false,
      RCASPName = testRcaspName,
      PrimaryContactDetails = RcaspContactDetails(ContactName = testContactName, EmailAddress = testRcaspEmail),
      SecondaryContactDetails = Some(RcaspContactDetails(ContactName = "Clavell", EmailAddress = "clavell@uva.edu.org"))
    )

  val individualRcaspDetails =
    IndividualRcaspDetails(
      RCASPID = "ZMCAR0123456788",
      IsRCASPUser = false,
      FirstName = testFirstName,
      LastName = testLastName,
      PrimaryContactDetails = RcaspContactDetails(ContactName = testContactName, EmailAddress = testRcaspEmail)
    )

  val displaySubscriptionIndividual = DisplaySubscriptionIndividual(testFirstName, testLastName)

  val displaySubscriptionOrganisation = DisplaySubscriptionOrganisation(testContactName)

  lazy val displaySubscriptionDetailsIndividual: DisplaySubscriptionDetails = DisplaySubscriptionDetails(
    carfReference = testCarfId,
    tradingName = None,
    gbUser = true,
    primaryContact = DisplaySubscriptionContact(
      individual = Some(DisplaySubscriptionIndividual("Jane", "Smith")),
      organisation = None,
      email = testEmail
    ),
    secondaryContact = None
  )

  val displaySubscriptionResponseIndividual = DisplaySubscriptionResponse(
    success = DisplaySubscriptionSuccess(
      processingDate = "2024-01-25T09:26:17Z",
      carfSubscriptionDetails = displaySubscriptionDetailsIndividual
    )
  )

  val displaySubscriptionDetailsOrg = DisplaySubscriptionDetails(
    carfReference = testCarfId,
    tradingName = Some(testTradingName),
    gbUser = true,
    primaryContact = DisplaySubscriptionContact(
      individual = None,
      organisation = Some(DisplaySubscriptionOrganisation(name = "John Doe")),
      email = testEmail
    ),
    secondaryContact = Some(
      DisplaySubscriptionContact(
        individual = None,
        organisation = Some(DisplaySubscriptionOrganisation(name = "Jane Doe")),
        email = "jane.doe@example.com"
      )
    )
  )

  val displaySubscriptionResponseOrganisation = DisplaySubscriptionResponse(
    success = DisplaySubscriptionSuccess(
      processingDate = "2024-01-25T09:26:17Z",
      carfSubscriptionDetails = displaySubscriptionDetailsOrg
    )
  )

  lazy val testSummaryListRow: SummaryListRow =
    SummaryListRowViewModel(
      key = Key(Text("TEST Key")),
      value = ValueViewModel(Text("TEST Value")),
      actions = Seq(
        ActionItemViewModel(
          Text("TEST Action"),
          controllers.upload.routes.UploadXmlController.onPageLoad().url
        ).withVisuallyHiddenText("TEST HIDDEN TEXT")
      )
    )

  lazy val testSummaryList: SummaryList = SummaryList(Seq(testSummaryListRow))

  val extractedFileDetailsTestData: ExtractedFileDetails =
    ExtractedFileDetails(
      messageRefId = testMessageRefId,
      sendingEntityIn = testRcaspId,
      rcaspName = Some(testRcaspName),
      messageTypeIndic = CARF701,
      hasOtherNexus = false,
      hasCryptoUsers = true,
      docTypeIndic = Some(OECD10),
      isTestData = true,
      allCryptoUsersAreCorrections = false,
      allCryptoUsersAreDeletions = false,
      reportType = TestData
    )

  val extractedFileDetailsNilReport: ExtractedFileDetails =
    ExtractedFileDetails(
      messageRefId = testMessageRefId,
      sendingEntityIn = testRcaspId,
      rcaspName = None,
      messageTypeIndic = CARF703,
      hasOtherNexus = false,
      hasCryptoUsers = false,
      docTypeIndic = None,
      isTestData = false,
      allCryptoUsersAreCorrections = false,
      allCryptoUsersAreDeletions = false,
      reportType = NilReport
    )

  lazy val testDateTime: LocalDateTime = LocalDateTime.of(2026, 8, 17, 16, 48)

  val businessRuleValidationErrors =
    BusinessRuleValidationErrors(
      fileError = Seq(
        FileError("50008", Some("MessageRefId element must be from 26 to 100 characters."))
      ),
      recordError = Seq(
        RecordError(
          "Temp 21",
          Some(
            "The value for OtherNexus Nexus must be either the same or a weaker nexus than the value of RCASP Nexus."
          ),
          Seq(
            "GB2026GB-XRCAS1234567890-CARF_Report2026_001-CryptoUsers-004",
            "GB2026GB-XRCAS1234567890-CARF_Report2026_001-CryptoUsers-005"
          )
        )
      )
    )

  def businessRuleValidationManyErrors(numErrors: Int) =
    BusinessRuleValidationErrors(
      fileError = (1 to numErrors).map { num =>
        FileError(num.toString, Some("MessageRefId element must be from 26 to 100 characters."))
      },
      recordError = Seq.empty
    )

  val orgSubmissionDetailsPassed = SubmissionDetails(
    testUploadId,
    testCarfId,
    Passed,
    testFileName,
    extractedFileDetailsTestData,
    organisationStandardRcaspDetails.copy(IsRCASPUser = true),
    displaySubscriptionDetailsOrg,
    submissionTime = Instant.now(clock),
    lastStatusUpdateTime = Instant.now(clock).plusSeconds(1),
    businessRuleErrors = BusinessRuleValidationErrors.apply()
  )

  val submissionDetailsFailed: SubmissionDetails =
    orgSubmissionDetailsPassed.copy(
      fileStatus = FileStatus.Failed,
      rcaspDetails = organisationStandardRcaspDetails,
      submissionTime = Instant.now(clock).minusSeconds(1),
      businessRuleErrors = businessRuleValidationErrors
    )

  val submissionDetailsVirus: SubmissionDetails =
    orgSubmissionDetailsPassed.copy(
      fileStatus = FileStatus.VirusFound,
      submissionTime = Instant.now(clock).minusSeconds(2)
    )

  val submissionDetailsUnprocessableErrorFile: SubmissionDetails =
    orgSubmissionDetailsPassed.copy(
      fileStatus = FileStatus.UnprocessableErrorFile,
      submissionTime = Instant.now(clock).minusSeconds(3)
    )

  val submissionDetailsUnexpectedError: SubmissionDetails =
    orgSubmissionDetailsPassed.copy(
      fileStatus = FileStatus.UnexpectedError,
      submissionTime = Instant.now(clock).minusSeconds(4)
    )

  val submissionDetailsPending: SubmissionDetails =
    orgSubmissionDetailsPassed.copy(
      fileStatus = FileStatus.Pending,
      rcaspDetails = individualRcaspDetails,
      submissionTime = Instant.now(clock).minusSeconds(5)
    )

  val submissionDetailsListSortedBySubmissionTime: Seq[SubmissionDetails] = Seq(
    orgSubmissionDetailsPassed,
    submissionDetailsFailed,
    submissionDetailsVirus,
    submissionDetailsUnprocessableErrorFile,
    submissionDetailsUnexpectedError,
    submissionDetailsPending
  )

  val extractedFileDetailsCarf = ExtractedFileDetails(
    messageRefId = "MSG-2024-0001",
    sendingEntityIn = "SENDER-001",
    rcaspName = Some("Acme Crypto Exchange Ltd"),
    messageTypeIndic = CARF701,
    hasOtherNexus = false,
    hasCryptoUsers = true,
    docTypeIndic = Some(OECD1),
    isTestData = false,
    allCryptoUsersAreCorrections = false,
    allCryptoUsersAreDeletions = false,
    reportType = NewInformation
  )

  lazy val testSubmissionRequest: SubmissionRequest = SubmissionRequest(
    fileName = FileName("test-file.xml"),
    uploadId = testUploadId,
    fileSize = 1024L,
    documentUrl = "http://localhost:8080/file",
    checksum = testChecksum,
    rcaspDetails = individualRcaspDetails,
    subscriptionDetails = displaySubscriptionDetailsIndividual,
    extractedFileDetails = extractedFileDetailsCarf
  )

  lazy val uploadDetailsUserAnswers: UploadedSuccessfully = UploadedSuccessfully(
    testFileName,
    testDownloadUrl,
    testFileSize,
    testChecksum
  )

  val submissionHistoryPassed: SubmissionHistoryPassed =
    SubmissionHistoryPassed(
      messageRefId = "MSG-2024-0001",
      rcaspName = "Nemona Champion",
      submissionTime = Instant.now(clock).minus(30, ChronoUnit.DAYS)
    )

  def submissionHistoryPassedList(numRecords: Int): Seq[SubmissionHistoryPassed] =
    (1 to numRecords).map(_ + 28).map { daysAgo =>
      SubmissionHistoryPassed(
        messageRefId = s"MSG-2024-00$daysAgo",
        rcaspName = "Other RCASP Ltd",
        submissionTime = Instant.now(clock).minus(daysAgo, ChronoUnit.DAYS)
      )
    }

  val detailsOfFilesSent: DetailsOfFilesSent =
    DetailsOfFilesSent(
      submissionDetailsListSortedBySubmissionTime :+ submissionHistoryPassed,
      totalPages = 1
    )

  val detailsOfFilesSentNoRecords: DetailsOfFilesSent = DetailsOfFilesSent(Seq.empty, totalPages = 0)

  val detailsOfFilesSentMultiplePages: DetailsOfFilesSent =
    DetailsOfFilesSent(submissionHistoryPassedList(50), totalPages = 3)
}
