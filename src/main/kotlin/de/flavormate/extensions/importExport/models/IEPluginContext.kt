/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.models

import de.flavormate.features.account.dao.models.AccountEntity
import io.quarkus.runtime.configuration.MemorySize
import tools.jackson.databind.json.JsonMapper

data class IEPluginContext(
  val currentUser: AccountEntity?,
  val objectMapper: JsonMapper,
  val maxImageSize: MemorySize,
)
