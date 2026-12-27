/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc.client

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FInternalErrorException
import de.flavormate.extensions.auth.oidc.dao.models.OIDCProviderEntity
import de.flavormate.extensions.auth.oidc.dto.models.OIDCExchangeForm
import de.flavormate.extensions.auth.oidc.utils.OIDCUtils
import io.quarkus.logging.Log
import jakarta.ws.rs.core.HttpHeaders
import org.apache.hc.client5.http.classic.methods.HttpGet
import org.apache.hc.client5.http.classic.methods.HttpPost
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity
import org.apache.hc.client5.http.impl.classic.BasicHttpClientResponseHandler
import org.apache.hc.client5.http.impl.classic.HttpClients
import org.apache.hc.core5.http.io.entity.EntityUtils
import org.apache.hc.core5.http.message.BasicNameValuePair
import tools.jackson.databind.JsonNode

object OIDCClient {
  fun fetchEndpoints(url: String): JsonNode {
    val cleanedUrl = OIDCUtils.cleanURL(url)

    val httpGet = HttpGet(cleanedUrl)

    val response =
      HttpClients.createDefault().use { client ->
        val response = client.execute(httpGet, BasicHttpClientResponseHandler())
        CustomObjectMapper.instance.readTree(response)
      }

    return response
  }

  /**
   * Exchanges the code of a login for the ID token.
   *
   * @throws FBadRequestException if the code or the login was wrong, so the user can try again
   * @throws FInternalErrorException if the provider or its configuration is the cause
   */
  fun exchangeToken(
    provider: OIDCProviderEntity,
    form: OIDCExchangeForm,
  ): String {
    val httpPost = HttpPost(provider.urlTokenEndpoint)

    httpPost.setHeader(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")

    val params =
      mutableListOf(
        BasicNameValuePair("client_id", provider.clientId),
        BasicNameValuePair("grant_type", "authorization_code"),
        BasicNameValuePair("code", form.code),
        BasicNameValuePair("code_verifier", form.codeVerifier),
        BasicNameValuePair("redirect_uri", form.redirectUri),
      )

    if (provider.clientSecret != null) {
      params.add(BasicNameValuePair("client_secret", provider.clientSecret))
    }

    httpPost.entity = UrlEncodedFormEntity(params)

    val (status, response) =
      try {
        HttpClients.createDefault().use { client ->
          client.execute(httpPost) {
            it.code to CustomObjectMapper.instance.readTree(EntityUtils.toString(it.entity))
          }
        }
      } catch (e: Exception) {
        Log.error("Identity provider ${provider.issuer} did not answer correctly", e)
        throw FInternalErrorException(
          "The identity provider did not answer correctly",
          code = ErrorCode.PROVIDER_ERROR,
        )
      }

    val error = response.path("error").asString("")
    val description = response.path("error_description").asString("")

    // The status differs between providers, but the name of the error is part of the standard
    if (error == "invalid_grant") {
      throw FBadRequestException(
        "The identity provider rejected the code: $description",
        code = ErrorCode.PROVIDER_ERROR,
      )
    }

    if (status !in 200..299 || error.isNotEmpty() || !response.isObject) {
      Log.error("Identity provider ${provider.issuer} answered $status: $error $description")
      throw FInternalErrorException(
        "The identity provider did not answer correctly",
        code = ErrorCode.PROVIDER_ERROR,
      )
    }

    return response.path("id_token").asString("").ifEmpty {
      throw FBadRequestException(
        "There is no ID token, the login needs the scope 'openid'",
        code = ErrorCode.PROVIDER_ERROR,
      )
    }
  }
}
