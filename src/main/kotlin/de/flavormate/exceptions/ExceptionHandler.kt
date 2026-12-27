/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import io.quarkus.logging.Log
import io.quarkus.security.AuthenticationFailedException
import io.quarkus.security.ForbiddenException
import io.quarkus.security.UnauthorizedException
import jakarta.validation.ConstraintViolationException
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.WebApplicationException
import jakarta.ws.rs.core.Context
import jakarta.ws.rs.core.Response
import jakarta.ws.rs.core.UriInfo
import jakarta.ws.rs.ext.ExceptionMapper
import jakarta.ws.rs.ext.Provider
import tools.jackson.core.JacksonException
import tools.jackson.databind.exc.MismatchedInputException

@Provider
class ExceptionHandler : ExceptionMapper<Throwable> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: Throwable): Response {
    Log.debug("An error occurred: ", exception)

    return ExceptionDto.response(
      uriInfo = uriInfo,
      status =
        if (exception is WebApplicationException) {
          exception.response.statusInfo
        } else {
          Response.Status.INTERNAL_SERVER_ERROR
        },
    )
  }
}

/**
 * Quarkus answers with `404` if the value of a query parameter cannot be converted, for example an
 * unknown enum entry or a text instead of a number. Unlike for unknown paths, there is a cause
 * then.
 */
@Provider
class ParameterExceptionHandler : ExceptionMapper<NotFoundException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: NotFoundException): Response {
    val cause = exception.cause ?: return ExceptionDto.response(uriInfo, Response.Status.NOT_FOUND)

    return ExceptionDto.response(uriInfo, Response.Status.BAD_REQUEST, message = describe(cause))
  }

  /** The cause contains the value, but not the name of the parameter */
  private fun describe(cause: Throwable): String {
    val text = cause.message.orEmpty()
    val name =
      uriInfo.queryParameters.entries
        .firstOrNull { (_, values) ->
          values.any { value -> value.split(",").any { it.isNotEmpty() && text.namesValue(it) } }
        }
        ?.key

    return if (name == null) "A parameter has an invalid value" else "'$name' has an invalid value"
  }

  /** `No enum constant de.flavormate.Diet.Meaty` or `For input string: "many"` */
  private fun String.namesValue(value: String) = endsWith(".$value") || contains("\"$value\"")
}

@Provider
class ValidationExceptionHandler : ExceptionMapper<ConstraintViolationException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: ConstraintViolationException): Response {
    val message =
      exception.constraintViolations.joinToString("\n") {
        "'${it.propertyPath.last().name}' ${it.message}"
      }

    return ExceptionDto.response(uriInfo, Response.Status.BAD_REQUEST, message = message)
  }
}

/** Replaces the handler of Quarkus, whose answer differs from [ExceptionDto] */
@Provider
class JsonExceptionHandler : ExceptionMapper<MismatchedInputException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: MismatchedInputException): Response {
    val field = describePath(exception.path)

    val message =
      if (field.isEmpty()) {
        "The request body has the wrong format"
      } else {
        "'$field' is missing or has an invalid value"
      }

    return ExceptionDto.response(uriInfo, Response.Status.BAD_REQUEST, message = message)
  }

  /** For example `ingredientGroups[0].label` */
  private fun describePath(path: List<JacksonException.Reference>): String =
    path
      .joinToString("") { it.propertyName?.let { name -> ".$name" } ?: "[${it.index}]" }
      .removePrefix(".")
}

// The handlers of Quarkus send no body or a plain text

@Provider
class UnauthorizedExceptionHandler : ExceptionMapper<UnauthorizedException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: UnauthorizedException): Response =
    ExceptionDto.response(
      uriInfo,
      Response.Status.UNAUTHORIZED,
      message = "A valid token is required",
    )
}

@Provider
class AuthenticationFailedExceptionHandler : ExceptionMapper<AuthenticationFailedException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: AuthenticationFailedException): Response =
    ExceptionDto.response(
      uriInfo,
      Response.Status.UNAUTHORIZED,
      message = "A valid token is required",
    )
}

@Provider
class ForbiddenExceptionHandler : ExceptionMapper<ForbiddenException> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: ForbiddenException): Response =
    ExceptionDto.response(
      uriInfo,
      Response.Status.FORBIDDEN,
      message = "The token does not have the required role",
    )
}
