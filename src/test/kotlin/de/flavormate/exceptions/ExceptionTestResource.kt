/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.exceptions

import jakarta.validation.constraints.NotBlank
import jakarta.ws.rs.GET
import jakarta.ws.rs.Path
import org.jboss.resteasy.reactive.RestQuery

/** Only exists in tests, fails in all the ways an endpoint can fail */
@Path("/test/exceptions")
class ExceptionTestResource {
  @GET
  @Path("/conflict")
  fun conflict(): String = throw FConflictException(message = "Already exists", id = "some-id")

  @GET @Path("/unexpected") fun unexpected(): String = error("internal details")

  @GET
  @Path("/validation")
  fun validation(
    @RestQuery @NotBlank name: String,
  ): Map<String, String> = mapOf("name" to name)

  @GET
  @Path("/validation-text")
  fun validationText(
    @RestQuery @NotBlank name: String,
  ): String = name
}
