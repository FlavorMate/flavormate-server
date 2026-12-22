/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.interfaces

import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.hibernate.orm.panache.kotlin.PanacheRepositoryBase
import java.time.LocalDateTime
import kotlin.reflect.KClass

abstract class CRepository<Entity : Any>(
  val clazz: KClass<Entity>,
) : PanacheRepositoryBase<Entity, String> {
  override fun findById(id: String): Entity? = find("id", id).firstResult()

  fun existsById(id: String): Boolean = count("id = ?1", id) > 0

  fun findIdsCreatedBefore(dateTime: LocalDateTime): List<String> {
    val entity = clazz.simpleName
    return find("select id from $entity where createdOn < ?1", dateTime)
      .project(String::class.java)
      .list()
  }

  fun findBySchema(schema: Int): PanacheQuery<Entity> = find("schema = ?1", schema)
}
