/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.repositories

import de.flavormate.features.recipeDraft.daos.models.RecipeDraftIngredientGroupItemNutritionEntity
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class RecipeDraftNutritionRepository :
  PanacheRepositoryBase<RecipeDraftIngredientGroupItemNutritionEntity, String> {
  fun deleteOrphan(): Long =
    delete(
      "from RecipeDraftIngredientGroupItemNutritionEntity n where not exists (select 1 from RecipeDraftIngredientGroupItemEntity i where i.nutrition = n)",
    )
}
