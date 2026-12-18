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

import play.api.Configuration
import play.api.Logger
import play.api.mvc.{RequestHeader, Result}
import uk.gov.hmrc.play.audit.http.connector.AuditConnector
import uk.gov.hmrc.play.bootstrap.backend.http.JsonErrorHandler
import uk.gov.hmrc.play.bootstrap.config.HttpAuditEvent
import uk.gov.hmrc.selfassessmentassist.api.controllers.ResultHeaders.*

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class ErrorHandler @Inject() (
    config: Configuration,
    auditConnector: AuditConnector,
    httpAuditEvent: HttpAuditEvent,
    idGenerator: IdGenerator
)(implicit ec: ExecutionContext)
    extends JsonErrorHandler(auditConnector, httpAuditEvent, config) {

  private val logger: Logger = Logger(this.getClass)

  private def withCorrelationId(request: RequestHeader): (RequestHeader, String) = {
    val correlationId =
      request.attrs.get(CorrelationId.Key).getOrElse(idGenerator.generateCorrelationId)

    (request.addAttr(CorrelationId.Key, correlationId), correlationId)
  }

  override def onClientError(request: RequestHeader, statusCode: Int, message: String): Future[Result] = {
    val (requestWithCorrelationId, correlationId) = withCorrelationId(request)

    logger.warn(s"[ErrorHandler][onClientError] status: $statusCode, correlationId: $correlationId")

    super
      .onClientError(requestWithCorrelationId, statusCode, message)
      .map(_.withStandardApiHeaders(correlationId))
  }

  override def onServerError(request: RequestHeader, exception: Throwable): Future[Result] = {
    val (requestWithCorrelationId, correlationId) = withCorrelationId(request)

    logger.warn(s"[ErrorHandler][onServerError] correlationId: $correlationId", exception)

    super
      .onServerError(requestWithCorrelationId, exception)
      .map(_.withStandardApiHeaders(correlationId))
  }

}
