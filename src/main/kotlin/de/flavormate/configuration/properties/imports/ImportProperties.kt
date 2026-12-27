/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.configuration.properties.imports

import java.util.Optional

interface ImportProperties {
  /** Hosts that imports may access although they belong to an internal network */
  fun allowedHosts(): Optional<List<String>>
}
