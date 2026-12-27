/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipe.repositories

import de.flavormate.features.recipe.daos.models.RecipeFileEntity
import de.flavormate.shared.interfaces.CRepository
import io.quarkus.panache.common.Page
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class RecipeFileRepository : CRepository<RecipeFileEntity>(RecipeFileEntity::class) {
  /** Images that failed before come last, so that they cannot block new ones */
  fun findAllTemporary(
    limit: Int,
    maxAttempts: Int,
  ): List<String> {
    val page = Page.ofSize(limit)
    val params = mapOf("maxAttempts" to maxAttempts)
    return find(
        "select id from RecipeFileEntity where temporaryFile is not null and failedAttempts < :maxAttempts order by failedAttempts, createdOn",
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

  fun renumberAll() = renumber(table = "v3__recipe__file", parent = "recipe_id")
}
