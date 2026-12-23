/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import jakarta.ws.rs.core.Response
import java.io.Serializable

/**
 * An error whose details are sent to the client.
 *
 * It has to be unchecked, because `@Transactional` only rolls back for unchecked exceptions.
 */
abstract class FException(
  val status: Response.Status,
  override val message: String,
  val code: ErrorCode,
  val id: String,
) : RuntimeException(message), Serializable

class FBadRequestException(
  message: String,
  code: ErrorCode = ErrorCode.INVALID_REQUEST,
  id: String = "",
) : FException(status = Response.Status.BAD_REQUEST, message = message, code = code, id = id)

class FConflictException(
  message: String,
  code: ErrorCode = ErrorCode.CONFLICT,
  id: String = "",
) : FException(status = Response.Status.CONFLICT, message = message, code = code, id = id)

class FForbiddenException(
  message: String,
  code: ErrorCode = ErrorCode.FORBIDDEN,
  id: String = "",
) : FException(status = Response.Status.FORBIDDEN, message = message, code = code, id = id)

class FNotFoundException(
  message: String,
  code: ErrorCode = ErrorCode.NOT_FOUND,
  id: String = "",
) : FException(status = Response.Status.NOT_FOUND, message = message, code = code, id = id)

class FUnauthorizedException(
  message: String,
  code: ErrorCode = ErrorCode.TOKEN_INVALID,
  id: String = "",
) : FException(status = Response.Status.UNAUTHORIZED, message = message, code = code, id = id)

class FInternalErrorException(
  message: String,
  code: ErrorCode = ErrorCode.INTERNAL_ERROR,
  id: String = "",
) :
  FException(
    status = Response.Status.INTERNAL_SERVER_ERROR,
    message = message,
    code = code,
    id = id,
  )
