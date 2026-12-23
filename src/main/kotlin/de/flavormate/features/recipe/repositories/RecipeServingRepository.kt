/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipe.repositories

import de.flavormate.features.recipe.daos.models.ServingEntity
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class RecipeServingRepository : PanacheRepositoryBase<ServingEntity, String> {
  fun deleteOrphan(): Long =
    delete(
      "from ServingEntity s where not exists (select 1 from RecipeEntity r where r.serving = s)",
    )
}
