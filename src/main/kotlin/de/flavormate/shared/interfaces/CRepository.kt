/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.interfaces

import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import java.time.Instant
import kotlin.reflect.KClass

abstract class CRepository<Entity : Any>(
  val clazz: KClass<Entity>,
) : PanacheRepositoryBase<Entity, String> {
  override fun findById(id: String): Entity? = find("id", id).firstResult()

  fun existsById(id: String): Boolean = count("id = ?1", id) > 0

  fun findIdsCreatedBefore(dateTime: Instant): List<String> {
    val entity = clazz.simpleName
    return find("select id from $entity where createdOn < ?1", dateTime)
      .project(String::class.java)
      .list()
  }

  fun findBySchema(schema: Int): PanacheQuery<Entity> = find("schema = ?1", schema)

  /**
   * Closes gaps in the positions of images. Works directly in the database, which also deletes
   * images by foreign keys, unnoticed by the loaded entities.
   */
  protected fun renumber(
    table: String,
    parent: String,
  ) {
    getEntityManager().flush()
    getEntityManager()
      .createNativeStatement(
        """
        UPDATE $table f
        SET index = sorted.index
        FROM (
          SELECT id, row_number() OVER (PARTITION BY $parent ORDER BY index, created_on, id) - 1 AS index
          FROM $table
        ) sorted
        WHERE sorted.id = f.id AND sorted.index <> f.index
        """,
      )
      .execute()
  }
}
