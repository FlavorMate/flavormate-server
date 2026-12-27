/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import jakarta.enterprise.context.ApplicationScoped
import jakarta.persistence.EntityManager
import jakarta.transaction.Transactional

/** Selects the covers of books, categories and tags, which are taken from their recipes. */
@ApplicationScoped
class CoverService(
  private val entityManager: EntityManager,
) {
  /**
   * Has to be called after every change to recipes, their images, or the recipes of a book,
   * category or tag.
   *
   * Works directly in the database, because deleted recipes and images are removed from other
   * tables by foreign keys, unnoticed by the loaded entities.
   */
  @Transactional
  fun updateCovers() {
    // Pending changes of loaded entities would otherwise be missing
    entityManager.flush()

    // Recipes whose cover was deleted, although they have other images
    entityManager
      .createNativeStatement(
        """
        UPDATE v3__recipe r
        SET cover_file = newest.file_id, cover_chosen = false
        FROM (
          SELECT DISTINCT ON (f.recipe_id) f.recipe_id, f.id AS file_id
          FROM v3__recipe__file f
          ORDER BY f.recipe_id, f.created_on DESC, f.id
        ) newest
        WHERE newest.recipe_id = r.id AND r.cover_file IS NULL
        """,
      )
      .execute()

    for (type in listOf("book", "category", "tag")) {
      // The recipe with the newest cover image, or null if there is none
      entityManager
        .createNativeStatement(
          """
          UPDATE v3__$type t
          SET cover_recipe = newest.recipe_id
          FROM v3__$type t2
          LEFT JOIN (
            SELECT DISTINCT ON (tr.${type}_id) tr.${type}_id AS type_id, r.id AS recipe_id
            FROM v3__${type}__recipe tr
            JOIN v3__recipe r ON r.id = tr.recipe_id
            JOIN v3__recipe__file f ON f.id = r.cover_file
            ORDER BY tr.${type}_id, f.created_on DESC, r.id
          ) newest ON newest.type_id = t2.id
          WHERE t2.id = t.id AND t.cover_recipe IS DISTINCT FROM newest.recipe_id
          """,
        )
        .execute()
    }
  }
}
