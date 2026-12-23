/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.features.tag.daos.models.TagEntity
import de.flavormate.features.tag.repositories.TagRepository
import de.flavormate.shared.extensions.toKebabCase
import de.flavormate.shared.services.CoverService
import io.quarkus.logging.Log
import io.quarkus.runtime.Startup
import io.quarkus.scheduler.Scheduled
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional

@ApplicationScoped
class TagCron(
  private val tagRepository: TagRepository,
  private val coverService: CoverService,
) {
  @Scheduled(cron = "0 0 0 * * ?")
  @Startup
  @Transactional
  fun run() {
    Log.info("Start tag cleanup")

    Log.info("Cleaning up orphan tags")
    cleanOrphanTags()
    Log.info("Finished cleaning up orphan tags")

    Log.info("Cleaning up tag labels")
    cleanTagLabels()
    Log.info("Finished cleaning up tag labels")

    Log.info("Finished tag cleanup")
  }

  @Transactional
  fun cleanOrphanTags() {
    val deletedTags = tagRepository.deleteOrphanTags()
    Log.info("Deleted $deletedTags orphaned tags")
  }

  /** Tags whose labels become equal are merged, those without any letter or number are deleted */
  @Transactional
  fun cleanTagLabels() {
    val tagsByLabel = tagRepository.findAll().list().groupBy { it.label.toKebabCase() }
    var tagsDeleted = false

    for ((label, tags) in tagsByLabel) {
      if (label.isEmpty()) {
        tags.forEach { delete(it, "it contains no letters or numbers") }
        tagsDeleted = true
        continue
      }

      val tag = tags.find { it.label == label } ?: tags.first()

      if (tag.label != label) {
        Log.info("Tag '${tag.label}' was unoptimized and was optimized: '$label'")
        tag.label = label
      }

      for (duplicate in tags - tag) {
        tag.recipes.addAll(duplicate.recipes)
        delete(duplicate, "it was merged with '$label'")
        tagsDeleted = true
      }
    }

    if (tagsDeleted) coverService.updateCovers()
  }

  private fun delete(
    tag: TagEntity,
    reason: String,
  ) {
    tagRepository.delete(tag)
    Log.info("Tag '${tag.label}' was deleted, because $reason")
  }
}
