/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.book.daos.models

import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.shared.models.entities.OwnedEntity
import jakarta.persistence.*
import java.util.*

@Entity
@Table(name = "v3__book")
class BookEntity : OwnedEntity() {
  lateinit var label: String

  var visible: Boolean = false

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
    name = "v3__book__subscriber",
    joinColumns = [JoinColumn(name = "book_id")],
    inverseJoinColumns = [JoinColumn(name = "account_id")],
  )
  var subscriber: MutableSet<AccountEntity> = mutableSetOf()

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
    name = "v3__book__recipe",
    joinColumns = [JoinColumn(name = "book_id")],
    inverseJoinColumns = [JoinColumn(name = "recipe_id")],
  )
  var recipes: MutableSet<RecipeEntity> = mutableSetOf()

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "cover_recipe", referencedColumnName = "id")
  var coverRecipe: RecipeEntity? = null

  /** Whether something has changed. The same applies to the following functions. */
  fun addSubscriber(account: AccountEntity): Boolean =
    subscriber.none { it.id == account.id } && subscriber.add(account)

  fun removeSubscriber(account: AccountEntity): Boolean = subscriber.removeIf {
    it.id == account.id
  }

  fun addRecipe(recipe: RecipeEntity): Boolean =
    recipes.none { it.id == recipe.id } && recipes.add(recipe)

  fun removeRecipe(recipe: RecipeEntity): Boolean = recipes.removeIf { it.id == recipe.id }

  override fun hashCode(): Int = Objects.hash(id, label, visible)

  companion object {
    fun create(
      account: AccountEntity,
      label: String,
    ): BookEntity =
      BookEntity().apply {
        this.ownedBy = account
        this.ownedById = account.id
        this.label = label
        this.visible = false
      }
  }
}
