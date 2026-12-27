/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException

/**
 * The disk space that unpacked ZIP files may use. A small file can contain far more data than the
 * server has space for.
 *
 * Share one instance between all files of an import, otherwise many files together exceed it.
 */
class UnzipLimit(
  private var remaining: Long,
) {
  /** Call it before writing [bytes] to the disk. */
  fun use(bytes: Long) {
    if (bytes > remaining) {
      throw FBadRequestException(
        "The ZIP file is too large when unpacked",
        code = ErrorCode.FILE_TOO_LARGE,
      )
    }

    remaining -= bytes
  }
}
