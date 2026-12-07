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

import base.SpecBase
import models.DocTypeIndic.*
import models.MessageTypeIndic.*
import models.ReportType.*
import play.api.libs.json.*

class ExtractedFileDetailsSpec extends SpecBase {

  "ExtractedFileDetails" - {

    "JSON format" - {
      val base = ExtractedFileDetails(
        messageRefId = testMessageRefId,
        sendingEntityIn = testRcaspId,
        rcaspName = Some(testRcaspName),
        messageTypeIndic = CARF701,
        hasOtherNexus = false,
        hasCryptoUsers = true,
        docTypeIndic = Some(OECD1),
        isTestData = false,
        allCryptoUsersAreCorrections = false,
        allCryptoUsersAreDeletions = false,
        reportType = NewInformation
      )

      "must write reportType as its case name" in {
        val json = Json.toJson(base)

        (json \ "reportType").as[String] mustBe "NewInformation"
      }

      "must round trip" in {
        val original = base.copy(reportType = CorrectedInformationForExistingReport)

        Json.toJson(original).as[ExtractedFileDetails] mustBe original
      }

      "must fail to read an unknown reportType" in {
        val json = Json.toJson(base).as[JsObject] + ("reportType" -> JsString("NotARealType"))

        json.validate[ExtractedFileDetails].isError mustBe true
      }

      "must fail to read a payload without reportType" in {
        val json = Json.toJson(base).as[JsObject] - "reportType"

        json.validate[ExtractedFileDetails].isError mustBe true
      }

      "must read every ReportType case name" in {
        ReportType.values.foreach { reportType =>
          val json = Json.toJson(base).as[JsObject] + ("reportType" -> JsString(reportType.toString))

          json.as[ExtractedFileDetails].reportType mustBe reportType
        }
      }
    }
  }
}
