/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.daos.models

import com.fasterxml.jackson.annotation.JsonIgnore
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.recipe.daos.models.RecipeFileEntity
import de.flavormate.shared.models.entities.OwnedEntity
import de.flavormate.utils.MimeTypes
import jakarta.persistence.*

@Entity
@Table(name = "v3__recipe_draft__file")
class RecipeDraftFileEntity : OwnedEntity() {
  @Column(name = "mime_type") lateinit var mimeType: String

  @Column(name = "origin_id") var originId: String? = null

  /** Position within the images, starting at 0 */
  var index: Int = 0

  /** How the files are stored, see [de.flavormate.core.cron.FileCron] */
  var schema: Int = 3

  @Column(name = "temporary_file") var temporaryFile: String? = null

  /** How often [de.flavormate.core.cron.ImageCron] could not convert this image */
  @Column(name = "failed_attempts") var failedAttempts: Int = 0

  @JsonIgnore
  @ManyToOne
  @JoinColumn(name = "recipe_draft_id", referencedColumnName = "id")
  lateinit var recipeDraft: RecipeDraftEntity

  val isTemporary
    get() = temporaryFile != null

  companion object {
    fun create(
      account: AccountEntity,
      recipeDraft: RecipeDraftEntity,
      index: Int,
      temporaryFile: String?,
    ): RecipeDraftFileEntity =
      RecipeDraftFileEntity().apply {
        this.ownedBy = account
        this.ownedById = account.id
        this.recipeDraft = recipeDraft
        this.index = index
        this.mimeType = MimeTypes.WEBP_MIME
        this.temporaryFile = temporaryFile
      }

    fun createFromRecipe(
      account: AccountEntity,
      recipeDraft: RecipeDraftEntity,
      recipeFile: RecipeFileEntity,
    ): RecipeDraftFileEntity =
      // The smaller versions might not exist yet
      create(account, recipeDraft, recipeFile.index, recipeFile.temporaryFile).apply {
        this.originId = recipeFile.id
      }
  }
}
