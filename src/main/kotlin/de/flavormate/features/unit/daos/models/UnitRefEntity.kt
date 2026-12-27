/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.unit.daos.models

import de.flavormate.shared.models.entities.CoreEntity
import jakarta.persistence.Entity
import jakarta.persistence.Table

@Entity
@Table(name = "v3__unit_ref")
class UnitRefEntity : CoreEntity() {
  lateinit var description: String

  companion object {
    /** Id of gram, set by a migration */
    const val GRAM_ID = "a736bf0e-e8a4-4605-a173-c710bfa0a4e4"
  }
}
