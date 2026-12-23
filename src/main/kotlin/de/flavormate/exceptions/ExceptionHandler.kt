/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import io.quarkus.logging.Log
import jakarta.validation.ConstraintViolationException
import jakarta.ws.rs.NotFoundException
import jakarta.ws.rs.WebApplicationException
import jakarta.ws.rs.core.*
import jakarta.ws.rs.ext.ExceptionMapper
import jakarta.ws.rs.ext.Provider
import tools.jackson.core.JacksonException
import tools.jackson.databind.exc.MismatchedInputException

@Provider
class ExceptionHandler : ExceptionMapper<Throwable> {
  @Context private lateinit var uriInfo: UriInfo

  override fun toResponse(exception: Throwable): Response {
    val status: Response.Status =
      if (exception is WebApplicationException) {
        Response.Status.fromStatusCode(exception.response.status)
      } else {
        Response.Status.INTERNAL_SERVER_ERROR
      }

    val data =
      ExceptionDto(
        request = uriInfo.requestUri.toString(),
        statusCode = status.statusCode,
        statusText = status.name,
        message = "An error occurred",
      )
    val response =
      Response.status(status)
        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
        .entity(data)
        .build()

    Log.debug("An error occurred: ", exception)

    return response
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
    val cause = exception.cause
    val status = if (cause == null) Response.Status.NOT_FOUND else Response.Status.BAD_REQUEST

    val data =
      ExceptionDto(
        request = uriInfo.requestUri.toString(),
        statusCode = status.statusCode,
        statusText = status.name,
        message = if (cause == null) "An error occurred" else describe(cause),
      )

    return Response.status(status)
      .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
      .entity(data)
      .build()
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

    val status = Response.Status.BAD_REQUEST

    val data =
      ExceptionDto(
        request = uriInfo.requestUri.toString(),
        statusCode = status.statusCode,
        statusText = status.name,
        message = message,
      )

    val response =
      Response.status(status)
        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
        .entity(data)
        .build()

    return response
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

    val status = Response.Status.BAD_REQUEST

    val data =
      ExceptionDto(
        request = uriInfo.requestUri.toString(),
        statusCode = status.statusCode,
        statusText = status.name,
        message = message,
      )

    return Response.status(status)
      .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON)
      .entity(data)
      .build()
  }

  /** For example `ingredientGroups[0].label` */
  private fun describePath(path: List<JacksonException.Reference>): String =
    path
      .joinToString("") { it.propertyName?.let { name -> ".$name" } ?: "[${it.index}]" }
      .removePrefix(".")
}
