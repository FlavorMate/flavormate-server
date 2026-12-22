/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.configuration.jackson

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.annotation.Nulls
import jakarta.inject.Singleton
import jakarta.ws.rs.Produces
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.SerializationFeature
import tools.jackson.databind.json.JsonMapper

class CustomObjectMapper {
  companion object {
    /**
     * Lazily initialized, thread-safe shared JSON mapper.
     *
     * The mapper is built from the common Jackson configuration, including discovered modules,
     * tolerant deserialization for unknown properties, indented output, and omission of null-valued
     * properties during serialization.
     */
    val instance: JsonMapper by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { createBuilder().build() }

    /**
     * Lazily initialized, thread-safe JSON mapper used by the import/export plugin context.
     *
     * This mapper is built from the shared mapper configuration and additionally skips null values
     * and null collection or map contents during serialization and deserialization.
     */
    val ieInstance: JsonMapper by
      lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        return@lazy createBuilder()
          .changeDefaultNullHandling { nulls ->
            nulls.withContentNulls(Nulls.SKIP).withValueNulls(Nulls.SKIP)
          }
          .build()
      }

    /**
     * Creates a new builder with the common configuration. Builders are mutable, so every mapper
     * needs its own one.
     *
     * The builder discovers and registers available modules, ignores unknown properties during
     * deserialization, enables indented JSON output, and omits properties with null values from
     * serialized output.
     */
    private fun createBuilder(): JsonMapper.Builder =
      JsonMapper.builder()
        .findAndAddModules()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .configure(SerializationFeature.INDENT_OUTPUT, true)
        .changeDefaultPropertyInclusion { incl ->
          incl.withContentInclusion(JsonInclude.Include.NON_NULL)
        }
        .changeDefaultPropertyInclusion { incl ->
          incl.withValueInclusion(JsonInclude.Include.NON_NULL)
        }
  }

  // Replaces the CDI producer for ObjectMapper built into Quarkus. The customizers of Quarkus must
  // not be applied, they would register the Kotlin module twice, which breaks the mapper.
  @Singleton @Produces fun objectMapper(): ObjectMapper = instance
}
