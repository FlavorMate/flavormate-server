/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.repositories

import de.flavormate.features.recipeDraft.daos.models.RecipeDraftFileEntity
import de.flavormate.shared.interfaces.CRepository
import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.panache.common.Page
import io.quarkus.panache.common.Sort
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class RecipeDraftFileRepository : CRepository<RecipeDraftFileEntity>(RecipeDraftFileEntity::class) {
  fun findByRecipeDraft(
    id: String,
    sort: Sort,
  ): PanacheQuery<RecipeDraftFileEntity> {
    val params = mapOf("id" to id)
    return find(
      query = "select f from RecipeDraftFileEntity f join f.recipeDraft rd where rd.id = :id",
      sort = sort,
      params = params,
    )
  }

  /** Images that failed before come last, so that they cannot block new ones */
  fun findAllTemporary(
    limit: Int,
    maxAttempts: Int,
  ): List<String> {
    val page = Page.ofSize(limit)
    val params = mapOf("maxAttempts" to maxAttempts)
    return find(
        "select id from RecipeDraftFileEntity where temporaryFile is not null and failedAttempts < :maxAttempts order by failedAttempts, createdOn",
        params,
      )
      .page(page)
      .project(String::class.java)
      .list()
  }

  fun updateDeleteTemporary(id: String): Int {
    val params = mapOf("id" to id)

    return update("temporaryFile = null where id = :id", params)
  }

  fun increaseFailedAttempts(id: String): Int {
    val params = mapOf("id" to id)

    return update("failedAttempts = failedAttempts + 1 where id = :id", params)
  }

  fun resetFailedAttempts(): Int = update("failedAttempts = 0 where failedAttempts > 0")

  /** Has to be called after images of recipes were deleted, which also deletes their copies. */
  fun renumberAll() = renumber(table = "v3__recipe_draft__file", parent = "recipe_draft_id")
}
