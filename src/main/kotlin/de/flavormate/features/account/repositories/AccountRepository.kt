/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account.repositories

import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.story.daos.models.StoryEntity
import de.flavormate.shared.constants.AllowedSorts
import de.flavormate.shared.enums.SearchOrderBy
import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import io.quarkus.panache.common.Sort
import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class AccountRepository : PanacheRepositoryBase<AccountEntity, String> {
  override fun findAll(sort: Sort): PanacheQuery<AccountEntity> {
    val sortColumn = sort.columns.firstOrNull()

    if (sortColumn?.name == AllowedSorts.adminAccounts.getValue(SearchOrderBy.LastActivity)) {
      // Accounts that have never logged in count as the oldest
      val direction =
        if (sortColumn.direction == Sort.Direction.Descending) {
          "desc nulls last"
        } else {
          "asc nulls first"
        }

      return find(
        query =
          "from AccountEntity a order by (select max(s.lastModifiedOn) from SessionEntity s where s.account = a) $direction, a.id",
      )
    }

    return find(query = "select a from AccountEntity a left join fetch a.sessions s", sort = sort)
  }

  fun findByNoRole(role: RoleTypes): PanacheQuery<AccountEntity> {
    val params = mapOf("role" to role)
    return find(
      query =
        "select a from AccountEntity a where not exists (select 1 from a.roles r where r.role = :role)",
      params = params,
    )
  }

  /**
   * Ignores the case. Older versions allowed usernames that differ only in their case, these have
   * to be written exactly.
   */
  fun findByUsername(username: String): AccountEntity? {
    val params = mapOf("username" to username)
    val accounts = list(query = "lower(username) = lower(:username)", params = params)

    return accounts.find { it.username == username } ?: accounts.singleOrNull()
  }

  /** Ignores the case in the same way as [findByUsername] */
  fun findByEmail(email: String): AccountEntity? {
    val params = mapOf("email" to email)
    val accounts = list(query = "lower(email) = lower(:email)", params = params)

    return accounts.find { it.email == email } ?: accounts.singleOrNull()
  }

  /** All accounts that prevent a new one with these values. Ignores the case */
  fun findAllByUsernameOrEmail(
    username: String,
    email: String,
  ): List<AccountEntity> {
    val params = mapOf("username" to username, "email" to email)
    return list(
      query = "lower(username) = lower(:username) or lower(email) = lower(:email)",
      params = params,
    )
  }

  /** Whether an admin other than [id] can log in */
  fun existsActiveAdminExcept(id: String): Boolean {
    val params = mapOf("role" to RoleTypes.Admin, "id" to id)
    return count(
      "select count(a) from AccountEntity a join a.roles r where r.role = :role and a.enabled = true and a.verified = true and a.id != :id",
      params,
    ) > 0
  }

  /** Whether another account than [id] uses the address. Ignores the case */
  fun existsByEmailExcept(
    email: String,
    id: String,
  ): Boolean {
    val params = mapOf("email" to email, "id" to id)

    return count("lower(email) = lower(:email) and id != :id", params) > 0
  }

  fun findBySearch(
    sort: Sort,
    query: String,
  ): PanacheQuery<AccountEntity> {
    val params = mapOf("query" to query)
    return find(
      query = "select a from AccountEntity a where locate(lower(:query), lower(a.displayName)) > 0",
      sort = sort,
      params = params,
    )
  }

  fun findRecipesByAccountId(
    id: String,
    sort: Sort,
  ): PanacheQuery<RecipeEntity> {
    val params = mapOf("id" to id)
    return find(
        query = "select r from AccountEntity a join a.recipes r where a.id = :id",
        sort = sort,
        params = params,
      )
      .project(RecipeEntity::class.java)
  }

  fun findStoriesByAccountId(
    id: String,
    sort: Sort,
  ): PanacheQuery<StoryEntity> {
    val params = mapOf("id" to id)
    return find(
        query = "select s from AccountEntity a join a.stories s where a.id = :id",
        sort = sort,
        params = params,
      )
      .project(StoryEntity::class.java)
  }
}
