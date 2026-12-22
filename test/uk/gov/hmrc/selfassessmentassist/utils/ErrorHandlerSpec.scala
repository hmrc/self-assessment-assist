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

package uk.gov.hmrc.selfassessmentassist.utils

import play.api.http.HttpErrorHandler
import play.api.mvc.{RequestHeader, Result}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.play.audit.http.connector.AuditConnector
import uk.gov.hmrc.play.bootstrap.backend.http.JsonErrorHandler
import uk.gov.hmrc.play.bootstrap.config.HttpAuditEvent
import uk.gov.hmrc.selfassessmentassist.mocks.MockIdGenerator
import uk.gov.hmrc.selfassessmentassist.support.UnitSpec

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.util.control.NoStackTrace

class ErrorHandlerSpec extends UnitSpec with MockIdGenerator {

  private val generatedCorrelationId = "generated-correlation-id"
  private val attributeCorrelationId = "request-attribute-correlation-id"

  private trait Test {
    val request: RequestHeader = FakeRequest("GET", "/test-path")

    private val auditConnector: AuditConnector = app.injector.instanceOf[AuditConnector]

    private val httpAuditEvent: HttpAuditEvent = app.injector.instanceOf[HttpAuditEvent]

    val handler: ErrorHandler = new ErrorHandler(app.configuration, auditConnector, httpAuditEvent, mockIdGenerator)

    val bootstrapHandler: JsonErrorHandler = new JsonErrorHandler(auditConnector, httpAuditEvent, app.configuration)

    def assertStandardHeaders(result: Future[Result], expectedId: String): Unit = {
      header("X-CorrelationId", result) shouldBe Some(expectedId)
      header("X-Content-Type-Options", result) shouldBe Some("nosniff")
    }

    def assertSameResponse(result: Future[Result], bootstrapResult: Future[Result]): Unit = {
      status(result) shouldBe status(bootstrapResult)
      contentType(result) shouldBe contentType(bootstrapResult)
      contentAsString(result) shouldBe contentAsString(bootstrapResult)
    }

  }

  "The configured HTTP error handler" should {
    "be the application's custom ErrorHandler" in {
      app.injector.instanceOf[HttpErrorHandler] shouldBe a[ErrorHandler]
    }
  }

  "onClientError" should {
    "generate a correlation ID when the request has no attribute" in new Test {
      MockIdGenerator.generateCorrelationId.returns(generatedCorrelationId).once()

      val result: Future[Result] = handler.onClientError(request, NOT_FOUND, "test")

      val bootstrapResult: Future[Result] = bootstrapHandler.onClientError(request, NOT_FOUND, "test")

      assertStandardHeaders(result, generatedCorrelationId)
      assertSameResponse(result, bootstrapResult)
    }

    "reuse the correlation ID from the request attribute" in new Test {
      MockIdGenerator.generateCorrelationId.never()

      val requestWithAttribute: RequestHeader = request.addAttr(CorrelationId.Key, attributeCorrelationId)

      val result: Future[Result] = handler.onClientError(requestWithAttribute, BAD_REQUEST, "test")

      val bootstrapResult: Future[Result] = bootstrapHandler.onClientError(requestWithAttribute, BAD_REQUEST, "test")

      assertStandardHeaders(result, attributeCorrelationId)
      assertSameResponse(result, bootstrapResult)
    }
  }

  "onServerError" should {
    "generate a correlation ID when the request has no attribute" in new Test {
      MockIdGenerator.generateCorrelationId.returns(generatedCorrelationId).once()

      val exception: Throwable = new RuntimeException("test") with NoStackTrace

      val result: Future[Result] = handler.onServerError(request, exception)

      val bootstrapResult: Future[Result] = bootstrapHandler.onServerError(request, exception)

      assertStandardHeaders(result, generatedCorrelationId)
      assertSameResponse(result, bootstrapResult)
    }

    "reuse the correlation ID from the request attribute" in new Test {
      MockIdGenerator.generateCorrelationId.never()

      val requestWithAttribute: RequestHeader = request.addAttr(CorrelationId.Key, attributeCorrelationId)

      val exception: Throwable = new RuntimeException("test") with NoStackTrace

      val result: Future[Result] = handler.onServerError(requestWithAttribute, exception)

      val bootstrapResult: Future[Result] = bootstrapHandler.onServerError(requestWithAttribute, exception)

      assertStandardHeaders(result, attributeCorrelationId)
      assertSameResponse(result, bootstrapResult)
    }
  }

}
