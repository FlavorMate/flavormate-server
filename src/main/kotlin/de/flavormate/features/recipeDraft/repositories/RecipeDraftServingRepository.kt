/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.repositories

import de.flavormate.features.recipeDraft.daos.models.RecipeDraftServingEntity
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class RecipeDraftServingRepository : PanacheRepositoryBase<RecipeDraftServingEntity, String> {
  fun deleteOrphan(): Long =
    delete(
      "from RecipeDraftServingEntity s where not exists (select 1 from RecipeDraftEntity r where r.serving = s)",
    )
}
