/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.dtos.models

import org.eclipse.microprofile.openapi.annotations.enums.SchemaType
import org.eclipse.microprofile.openapi.annotations.media.Schema
import org.eclipse.microprofile.openapi.annotations.media.SchemaProperty

/**
 * All that people without an account may know about the owner of a recipe. The API description also
 * contains the fields that everyone else receives.
 */
@Schema(
  requiredProperties = ["displayName"],
  properties =
    [
      SchemaProperty(name = "displayName", type = SchemaType.STRING),
      SchemaProperty(
        name = "id",
        type = SchemaType.STRING,
        description = "Missing in shared recipes",
      ),
      SchemaProperty(
        name = "username",
        type = SchemaType.STRING,
        description = "Missing in shared recipes",
      ),
      SchemaProperty(name = "avatar", implementation = AccountFileDto::class),
    ],
)
interface AccountNameDto {
  val displayName: String
}
