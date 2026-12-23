/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import jakarta.ws.rs.core.HttpHeaders
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.UriInfo

/** The body of every error */
data class ExceptionDto(
  val request: String,
  val statusCode: Int,
  val statusText: String,
  val code: ErrorCode,
  val message: String,
  val id: String? = null,
) {
  companion object {
    const val UNKNOWN = "An error occurred"

    fun create(
      request: String,
      status: Response.StatusType,
      message: String,
      code: ErrorCode = ErrorCode.of(status.statusCode),
      id: String? = null,
    ) =
      ExceptionDto(
        request = request,
        statusCode = status.statusCode,
        // Unlike the reason phrase, this is the same for every version of HTTP
        statusText = Response.Status.fromStatusCode(status.statusCode)?.name ?: "UNKNOWN",
        code = code,
        message = message,
        id = id,
      )

    fun response(
      uriInfo: UriInfo,
      status: Response.StatusType,
      message: String = UNKNOWN,
      code: ErrorCode = ErrorCode.of(status.statusCode),
      id: String? = null,
    ): Response =
      Response.status(status)
        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
        .entity(create(uriInfo.requestUri.toString(), status, message, code, id))
        .build()
  }
}
