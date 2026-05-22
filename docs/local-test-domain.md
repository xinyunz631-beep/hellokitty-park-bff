# Local Test Domain

This project uses `sslip.io` as the default free test-domain option. It does not need an account. The IP address is embedded in the domain name, and DNS resolves it back to that IP.

## Ready-To-Use Local Domains

For services running on this Mac:

```text
http://bff.127-0-0-1.sslip.io:8080
http://order.127-0-0-1.sslip.io:8081
http://promotion.127-0-0-1.sslip.io:8082
http://member.127-0-0-1.sslip.io:8083
http://pay.127-0-0-1.sslip.io:8084
http://menu.127-0-0-1.sslip.io:8085
http://admin-config.127-0-0-1.sslip.io:8086
http://xxl-job.127-0-0-1.sslip.io:8087
http://xxl-job-admin.127-0-0-1.sslip.io:8088/xxl-job-admin
http://nacos.127-0-0-1.sslip.io:18848
http://rabbitmq.127-0-0-1.sslip.io:15672
```

Print the current local, LAN, and public-IP domain list:

```bash
scripts/print-test-domains.sh
```

## Phone Or Same Wi-Fi Device

Use the LAN URLs printed by `scripts/print-test-domains.sh`, for example:

```text
http://bff.192-168-0-160.sslip.io:8080
```

The Spring service must be reachable from the LAN. If needed, start the service with a bind address that accepts LAN traffic:

```bash
mvn -pl hellokitty-park-bff-service -am spring-boot:run -Dspring-boot.run.arguments=--server.address=0.0.0.0
```

## Stable Custom Free Subdomain

For a custom free subdomain such as:

```text
hellokitty-park.duckdns.org
```

create a free DuckDNS domain, then update it with:

```bash
DUCKDNS_DOMAIN=hellokitty-park DUCKDNS_TOKEN=your-token scripts/update-duckdns.sh
```

DuckDNS only maps a domain to your public IP. To access local services from the internet, your router still needs port forwarding and your Mac firewall must allow the service port. For third-party HTTPS callbacks, use DuckDNS with a reverse proxy and certificate, or use a tunnel service.

## Stable Public HTTPS Tunnel

The current public HTTPS entry for the deployed test environment is:

```text
https://hellokitty-uat.yoursite.xin
```

For other people, phones outside your Wi-Fi, or WeChat callback testing against a local service, use ngrok. This Mac already has the ngrok agent token configured, and the free static HTTPS domain is:

```text
https://probiotic-bounce-feisty.ngrok-free.dev
```

Start the tunnel to local BFF port `8080`:

```bash
scripts/start-ngrok-tunnel.sh
```

Forward to a different local port or address:

```bash
scripts/start-ngrok-tunnel.sh 8087
scripts/start-ngrok-tunnel.sh http://localhost:8087
```

Read the current URL:

```bash
cat logs/local/ngrok-tunnel.url
```

Check BFF health through the public URL:

```bash
curl -H 'ngrok-skip-browser-warning: 1' https://probiotic-bounce-feisty.ngrok-free.dev/actuator/health
```

ngrok free domains may show a browser warning page for normal browser visits. API clients and callbacks are usually fine; when using `curl` or an API testing tool, add the `ngrok-skip-browser-warning: 1` header.

Stop the tunnel:

```bash
scripts/stop-ngrok-tunnel.sh
```

If you ever want ngrok to allocate a non-static URL instead, run:

```bash
NGROK_URL=auto scripts/start-ngrok-tunnel.sh
```

On another machine, configure ngrok first with `ngrok config add-authtoken <your-token>`. Do not commit the token into this repository.

## Temporary Public HTTPS Tunnel

For other people, phones outside your Wi-Fi, or WeChat callback testing, use localhost.run. It is accountless and exposes a public HTTPS URL:

```bash
scripts/start-localhostrun-tunnel.sh
```

The script forwards local BFF port `8080` by default and prints a public HTTPS URL like:

```text
https://example.lhr.life
```

Forward to a different local port:

```bash
scripts/start-localhostrun-tunnel.sh 8087
```

Read the current URL:

```bash
cat logs/local/localhostrun-tunnel.url
```

Stop the tunnel:

```bash
scripts/stop-localhostrun-tunnel.sh
```

Cloudflare Quick Tunnel is also available, but it may be blocked by some local networks:

```bash
scripts/start-cloudflare-tunnel.sh
```

The script forwards to `http://localhost:8080` by default and prints a public HTTPS URL like:

```text
https://example.trycloudflare.com
```

The script uses Cloudflare Tunnel over HTTP/2 by default because it is usually friendlier to local networks than QUIC. Override it only when needed:

```bash
TUNNEL_PROTOCOL=quic scripts/start-cloudflare-tunnel.sh
```

Forward to a different local service:

```bash
scripts/start-cloudflare-tunnel.sh http://localhost:8087
```

Read the current URL:

```bash
cat logs/local/cloudflare-tunnel.url
```

Attach to the background session:

```bash
screen -r hellokitty-cloudflare-tunnel
```

Detach from the session with `Ctrl+A`, then `D`.

Stop the tunnel:

```bash
scripts/stop-cloudflare-tunnel.sh
```

localhost.run and Cloudflare Quick Tunnel are free and accountless, but the generated public URL is temporary and can change after restart. Use ngrok when you need the stable free HTTPS domain above.

References:

- https://sslip.io/
- https://www.duckdns.org/
- https://ngrok.com/
- https://localhost.run/
