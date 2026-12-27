# Private certificates

The server connects to your mail server and to identity providers. It accepts their certificates only if a public
certificate authority issued them. If yours come from your own authority, the server has to be told about it.

You need this page if the server does not start because of an identity provider and the log contains this message, or if
mails fail with a private certificate:

```text
unable to find valid certification path to requested target
```

This is not about the certificate visitors see. That one belongs into your [reverse proxy](../installation/reverse-proxy.md).

## Add your authority

You need the certificate of your authority as a PEM file, here `ca.pem`. The commands copy Java's list of trusted
authorities and add yours.

=== "Docker"

    1. Create the list in the folder with the `docker-compose.yaml`:

        ```bash
        docker compose run --rm --no-deps -T --entrypoint sh backend -c '
          cp "$JAVA_HOME/lib/security/cacerts" /tmp/truststore && chmod u+w /tmp/truststore &&
          cat > /tmp/ca.pem &&
          keytool -importcert -noprompt -alias my-ca -file /tmp/ca.pem \
            -keystore /tmp/truststore -storepass changeit >&2 &&
          cat /tmp/truststore' < ca.pem > truststore
        sudo mv truststore data/backend/truststore
        ```

    2. Add it to the volumes of the backend:

        ```yaml title="docker-compose.yaml"
              - ./data/backend/truststore:/opt/app/truststore:ro
        ```

    3. Tell Java to use it, then run `docker compose up -d`:

        ```bash title=".env"
        JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStore=/opt/app/truststore
        ```

    !!! warning "Not `JAVA_OPTS`"

        The image uses `JAVA_OPTS` for its own settings. Setting it replaces them.

=== "JAR"

    ```bash
    cp "$JAVA_HOME/lib/security/cacerts" truststore && chmod u+w truststore
    keytool -importcert -noprompt -alias my-ca -file ca.pem -keystore truststore -storepass changeit
    java -Djavax.net.ssl.trustStore=truststore -jar flavormate-server.jar
    ```

Create the list again from time to time, for example with major updates. It is a copy and does not receive new public
authorities.

## Names have to match

The certificate must contain the name the server uses to connect, i.e. `FLAVORMATE_MAILER_HOST` or the host in
`FLAVORMATE_AUTH_OIDC[n]_URL`. A mail server that is reached by its container name needs a certificate for that name.
