/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.categoryGroup.repositories

import de.flavormate.features.categoryGroup.daos.models.CategoryGroupEntity
import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import io.quarkus.panache.common.Sort
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class CategoryGroupRepository : PanacheRepositoryBase<CategoryGroupEntity, String> {
  fun findAll(
    sort: Sort,
    language: String,
  ): PanacheQuery<CategoryGroupEntity> {
    val params = mapOf("language" to language)
    return find(
      query =
        "select c from CategoryGroupEntity c left join c.localizations l where l.id.language = :language",
      sort = sort,
      params = params,
    )
  }
}
