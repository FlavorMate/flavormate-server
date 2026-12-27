/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipe.daos.models

import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.shared.models.entities.OwnedEntity
import de.flavormate.utils.MimeTypes
import jakarta.persistence.*

@Entity
@Table(name = "v3__recipe__file")
class RecipeFileEntity : OwnedEntity() {
  @Column(name = "mime_type") lateinit var mimeType: String

  // Recipes and their cover file reference each other. Without `nullable = false` Hibernate would
  // insert the file without its recipe first, which the database rejects.
  @ManyToOne
  @JoinColumn(name = "recipe_id", referencedColumnName = "id", nullable = false)
  lateinit var recipe: RecipeEntity

  /** Position within the images, starting at 0 */
  var index: Int = 0

  /** How the files are stored, see [de.flavormate.core.cron.FileCron] */
  var schema: Int = 3

  @Column(name = "temporary_file") var temporaryFile: String? = null

  /** How often [de.flavormate.core.cron.ImageCron] could not convert this image */
  @Column(name = "failed_attempts") var failedAttempts: Int = 0

  val isTemporary
    get() = temporaryFile != null

  companion object {
    fun create(
      account: AccountEntity,
      recipe: RecipeEntity,
      temporaryFile: String?,
    ) =
      RecipeFileEntity().apply {
        this.ownedBy = account
        this.ownedById = account.id
        this.mimeType = MimeTypes.WEBP_MIME
        this.recipe = recipe
        this.temporaryFile = temporaryFile
      }
  }
}
