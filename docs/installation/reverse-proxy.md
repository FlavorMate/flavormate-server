# Reverse proxy

The server speaks plain HTTP. For access from the internet, put a reverse proxy in front of it that handles HTTPS. The
proxy has to

- forward **WebSocket** connections, which tell the app about new content,
- accept **large requests**, because images and import files are uploaded,
- pass on the **`Authorization` header**, which most proxies do by default.

=== "Caddy"

    Caddy gets the certificate itself, forwards WebSockets and has no size limit by default.

    ```text title="Caddyfile"
    flavormate.example.com {
      reverse_proxy localhost:8080
    }
    ```

=== "nginx"

    ```nginx title="flavormate.conf"
    map $http_upgrade $connection_upgrade {
      default upgrade;
      ''      close;
    }

    server {
      listen 443 ssl;
      server_name flavormate.example.com;

      ssl_certificate     /path/to/fullchain.pem;
      ssl_certificate_key /path/to/privkey.pem;

      # The default of 1 MB is too small for most photos
      client_max_body_size 1G;

      location / {
        proxy_pass http://localhost:8080;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection $connection_upgrade;

        # Keeps idle WebSocket connections open
        proxy_read_timeout 1h;
      }
    }
    ```

Then set the public address in the `.env` file and restart the server:

```bash title=".env"
FLAVORMATE_SERVER_URL=https://flavormate.example.com
```

The server builds all links from this address. It does not read `X-Forwarded-*` headers.

!!! tip "Close the direct way"

    With the proxy on the same host, change the port in the `docker-compose.yaml` to `"127.0.0.1:8080:8080"`. The server
    can then be reached only through the proxy.

## Hide technical information

`/q/info` shows the versions of the server, Java and the operating system to everybody. No client needs it, so you can
block the path:

=== "Caddy"

    ```text title="Caddyfile"
    flavormate.example.com {
      respond /q/* 404
      reverse_proxy localhost:8080
    }
    ```

=== "nginx"

    ```nginx title="flavormate.conf"
    # Inside the server block
    location /q/ {
      return 404;
    }
    ```

## Check it

```bash
curl https://flavormate.example.com/v3/version
```

If small images can be uploaded but large ones cannot, the size limit of the proxy is too low. The server has a limit of
its own, [`FLAVORMATE_SERVER_MAX_BODY_SIZE`](../configuration/environment.md#server).
