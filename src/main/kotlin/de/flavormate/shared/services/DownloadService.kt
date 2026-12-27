/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import io.quarkus.info.BuildInfo
import io.quarkus.logging.Log
import io.quarkus.runtime.configuration.MemorySize
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.file.Path
import kotlin.io.path.createTempFile
import kotlin.io.path.deleteIfExists
import kotlin.io.path.outputStream
import org.apache.commons.io.FileUtils
import org.apache.hc.client5.http.classic.methods.HttpGet
import org.apache.hc.client5.http.config.ConnectionConfig
import org.apache.hc.client5.http.config.RequestConfig
import org.apache.hc.client5.http.impl.DefaultRedirectStrategy
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient
import org.apache.hc.client5.http.impl.classic.HttpClients
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder
import org.apache.hc.core5.http.HttpHost
import org.apache.hc.core5.http.HttpRequest
import org.apache.hc.core5.http.protocol.HttpContext
import org.apache.hc.core5.net.URIBuilder
import org.apache.hc.core5.util.Timeout

/**
 * Downloads files from addresses that users enter.
 *
 * Failures have the same result, so that users cannot find out what exists in the network of the
 * server. The reason is only logged. The exception are files that are too large: they come from an
 * allowed address, and the user can do something about it.
 */
@ApplicationScoped
class DownloadService(
  private val buildInfo: BuildInfo,
  private val flavorMateProperties: FlavorMateProperties,
) {
  /**
   * Downloads a file, only over `https`. Returns null if that is not possible.
   *
   * @throws FBadRequestException if the file is larger than [maxFileSize]
   */
  fun downloadFile(
    uriBuilder: URIBuilder,
    maxFileSize: MemorySize,
  ): Path? = download(uriBuilder, maxFileSize, setOf("https"))

  /** Same as [downloadFile], but also accepts `http` */
  fun downloadPage(
    uriBuilder: URIBuilder,
    maxFileSize: MemorySize,
  ): Path? = download(uriBuilder, maxFileSize, setOf("https", "http"))

  private fun download(
    uriBuilder: URIBuilder,
    maxFileSize: MemorySize,
    schemes: Set<String>,
  ): Path? =
    try {
      val uri = uriBuilder.build()

      if (uri.scheme !in schemes) throw IOException("Only $schemes is supported")

      createClient(schemes).use { fetch(it, uri, maxFileSize.asLongValue()) }
    } catch (e: FileTooLargeException) {
      Log.error("Failed to download recipes $uriBuilder", e)
      val limit = FileUtils.byteCountToDisplaySize(maxFileSize.asLongValue())
      throw FBadRequestException(
        message = "The file is too large! The limit is $limit",
        code = ErrorCode.FILE_TOO_LARGE,
      )
    } catch (e: Exception) {
      Log.error("Failed to download recipes $uriBuilder", e)
      null
    }

  private fun fetch(
    client: CloseableHttpClient,
    uri: URI,
    maxFileSize: Long,
  ): Path =
    client.execute(HttpGet(uri)) { response ->
      if (response.code != 200) throw IOException("Unexpected status ${response.code}")

      if (response.entity.contentLength > maxFileSize) throw FileTooLargeException()

      val file = createTempFile()

      try {
        response.entity.content.use { save(it, file, maxFileSize) }
      } catch (e: Exception) {
        file.deleteIfExists()
        throw e
      }

      file
    }

  /** The length is not always known in advance, so it has to be checked while reading */
  private fun save(
    input: InputStream,
    file: Path,
    maxFileSize: Long,
  ) =
    file.outputStream().use { output ->
      val buffer = ByteArray(8192)
      var totalRead = 0L

      while (true) {
        val bytesRead = input.read(buffer)
        if (bytesRead == -1) break

        totalRead += bytesRead
        if (totalRead > maxFileSize) throw FileTooLargeException()

        output.write(buffer, 0, bytesRead)
      }
    }

  private fun createClient(schemes: Set<String>): CloseableHttpClient {
    val connections =
      PoolingHttpClientConnectionManagerBuilder.create()
        .setDnsResolver(
          PublicDnsResolver(flavorMateProperties.imports().allowedHosts().orElse(listOf())),
        )
        .setDefaultConnectionConfig(
          ConnectionConfig.custom()
            .setConnectTimeout(Timeout.ofSeconds(5))
            .setSocketTimeout(Timeout.ofSeconds(10))
            .build(),
        )
        .build()

    return HttpClients.custom()
      .setConnectionManager(connections)
      .setDefaultRequestConfig(
        RequestConfig.custom().setResponseTimeout(Timeout.ofSeconds(10)).build(),
      )
      .setRedirectStrategy(SchemeRedirectStrategy(schemes))
      .setUserAgent("FlavorMate/${buildInfo.version()}")
      .disableCookieManagement()
      .disableAutomaticRetries()
      .build()
  }

  private class FileTooLargeException : IOException("File too large")

  private class SchemeRedirectStrategy(
    private val schemes: Set<String>,
  ) : DefaultRedirectStrategy() {
    override fun isRedirectAllowed(
      currentTarget: HttpHost,
      newTarget: HttpHost,
      redirect: HttpRequest,
      context: HttpContext,
    ): Boolean =
      newTarget.schemeName in schemes &&
        super.isRedirectAllowed(currentTarget, newTarget, redirect, context)
  }
}
