/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.configuration.openapi

import io.quarkus.smallrye.openapi.OpenApiFilter
import org.eclipse.microprofile.openapi.OASFactory
import org.eclipse.microprofile.openapi.OASFilter
import org.eclipse.microprofile.openapi.models.OpenAPI
import org.eclipse.microprofile.openapi.models.Operation
import org.eclipse.microprofile.openapi.models.PathItem.HttpMethod
import org.eclipse.microprofile.openapi.models.media.Content
import org.eclipse.microprofile.openapi.models.media.Schema
import org.eclipse.microprofile.openapi.models.media.Schema.SchemaType
import org.eclipse.microprofile.openapi.models.parameters.Parameter

/**
 * Corrects what cannot be derived from the controllers, so that they do not need annotations for
 * the description. Runs once during the build.
 */
@OpenApiFilter(stages = [OpenApiFilter.RunStage.BUILD])
class ApiDescriptionFilter : OASFilter {
  companion object {
    private const val ERROR_SCHEMA = "ExceptionDto"
    private const val JSON = "application/json"
    private const val MULTIPART = "multipart/form-data"
    private const val URL_ENCODED = "application/x-www-form-urlencoded"
    private const val BINARY = "binary"
  }

  override fun filterOpenAPI(openAPI: OpenAPI) {
    openAPI.components?.schemas?.values?.forEach { schema ->
      allowMissingValues(schema)
      describeBytes(schema)
    }

    openAPI.paths?.pathItems?.forEach { (path, item) ->
      item.operations.forEach { (method, operation) ->
        operation.parameters?.forEach(::describeParameter)
        operation.requestBody?.content?.let(::describeForm)
        describeSuccess(method, operation)
        describeErrors(operation)

        operation.tags = operation.tags?.map { it.removeSuffix(" Controller") }

        // The token is a part of the address
        if ("{token}" in path) operation.security = emptyList()
      }
    }
  }

  /** Fields without a value are left out in responses and can be left out in requests */
  private fun allowMissingValues(schema: Schema) {
    val required = schema.required ?: return

    schema.required = required.filterNot { schema.properties?.get(it)?.isNullable() == true }
  }

  /** Unlike files, bytes inside of JSON are encoded */
  private fun describeBytes(schema: Schema) {
    schema.properties
      ?.values
      ?.filter { it.format == BINARY }
      ?.forEach {
        it.format = null
        it.contentEncoding = "base64"
      }
  }

  private fun Schema.isNullable(): Boolean =
    type?.contains(SchemaType.NULL) == true || anyOf?.any { it.isNullable() } == true

  private fun describeParameter(parameter: Parameter) {
    if (parameter.`in` != Parameter.In.QUERY) return

    val schema = parameter.schema ?: return

    if (schema.isNullable() || schema.defaultValue != null) parameter.required = false

    // Lists are separated by commas instead of repeating the parameter
    if (schema.type?.contains(SchemaType.ARRAY) == true) parameter.explode = false
  }

  /** Files can only be sent as multipart */
  private fun describeForm(content: Content) {
    val form = content.getMediaType(URL_ENCODED) ?: return

    form.schema?.let(::allowMissingValues)

    if (form.schema?.properties?.values?.any { it.isFile() } != true) {
      return
    }

    content.removeMediaType(URL_ENCODED)
    content.addMediaType(MULTIPART, form)
  }

  private fun Schema.isFile(): Boolean =
    format == BINARY || items?.isFile() == true || anyOf?.any { it.isFile() } == true

  private fun describeSuccess(
    method: HttpMethod,
    operation: Operation,
  ) {
    val responses = operation.responses ?: return

    // Methods without a result always answer with 204
    if (method == HttpMethod.POST) {
      responses.getAPIResponse("201")?.let {
        responses.removeAPIResponse("201")
        responses.addAPIResponse("204", it.description("No Content"))
      }
    }

    // The content of a `Response` is unknown. Except for redirects, all of them are files
    responses.getAPIResponse("200")?.content?.mediaTypes?.values?.forEach { mediaType ->
      if (mediaType.schema == null || mediaType.schema.isEmpty()) {
        mediaType.schema = OASFactory.createSchema().addType(SchemaType.STRING).format(BINARY)
      }
    }
  }

  private fun Schema.isEmpty(): Boolean =
    ref == null && type == null && anyOf == null && allOf == null && oneOf == null

  /** All errors look the same, `docs/api/errors.md` lists the status codes */
  private fun describeErrors(operation: Operation) {
    val responses = operation.responses ?: return

    listOf("400", "401", "403").forEach(responses::removeAPIResponse)

    responses.addAPIResponse(
      "default",
      OASFactory.createAPIResponse()
        .description("Error")
        .content(
          OASFactory.createContent()
            .addMediaType(
              JSON,
              OASFactory.createMediaType().schema(OASFactory.createSchema().ref(ERROR_SCHEMA)),
            ),
        ),
    )
  }
}
