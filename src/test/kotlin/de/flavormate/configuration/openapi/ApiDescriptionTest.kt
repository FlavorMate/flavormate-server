/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.configuration.openapi

import de.flavormate.exceptions.ErrorCode
import de.flavormate.testing.projectFile
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.path.json.JsonPath
import kotlin.io.path.createParentDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class ApiDescriptionTest {
  /** The app is built with this file, so that every change of the API is visible in Git */
  @Test
  fun `the published description is up to date`() {
    val current = given().get("/q/openapi?format=yaml").then().statusCode(200).extract().asString()
    val published = projectFile("docs/api/openapi.yaml")

    projectFile("build/openapi.yaml").createParentDirectories().writeText(current)

    assertThat(current)
      .withFailMessage(
        "The API has changed. Check the difference and run: " +
          "cp build/openapi.yaml docs/api/openapi.yaml",
      )
      .isEqualTo(published.readText())
  }

  @Test
  fun `operations have unique names`() {
    val names =
      description.getMap<String, Map<String, Any>>("paths").values.flatMap { path ->
        path.values.filterIsInstance<Map<*, *>>().map { it["operationId"] }
      }

    assertThat(names).hasSizeGreaterThan(100).doesNotContainNull().doesNotHaveDuplicates()
  }

  @Test
  fun `errors contain all codes`() {
    val schemas = description.setRootPath("components.schemas")

    assertThat(schemas.getList<String>("ErrorCode.enum"))
      .containsExactlyInAnyOrderElementsOf(ErrorCode.entries.map { it.name })
    assertThat(schemas.getList<String>("ExceptionDto.required"))
      .containsExactlyInAnyOrder("request", "statusCode", "statusText", "code", "message")
  }

  @Test
  fun `only fields that always exist are required`() {
    val schemas = description.setRootPath("components.schemas")

    assertThat(schemas.getList<String>("RecipeDraftUpdateDto.required")).isNullOrEmpty()
    assertThat(schemas.getList<String>("RecipeDtoFull.required"))
      .contains("id", "label", "files")
      .doesNotContain("cover", "description", "url")
  }

  private val description: JsonPath
    get() = given().get("/q/openapi?format=json").then().statusCode(200).extract().jsonPath()
}
