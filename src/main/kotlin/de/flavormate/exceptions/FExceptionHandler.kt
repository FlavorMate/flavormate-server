/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.UriInfo
import jakarta.ws.rs.ext.ExceptionMapper
import jakarta.ws.rs.ext.Provider

@Provider
class FExceptionHandler : ExceptionMapper<FException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: FException): Response =
    ExceptionDto.response(
      uriInfo = uriInfo,
      status = exception.status,
      message = exception.message,
      code = exception.code,
      id = exception.id,
    )
}
