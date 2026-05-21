#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'USAGE'
Usage:
  DUCKDNS_DOMAIN=your-subdomain DUCKDNS_TOKEN=your-token scripts/update-duckdns.sh

Optional:
  DUCKDNS_IP=1.2.3.4  Override detected public IP.

Notes:
  DUCKDNS_DOMAIN should be only the subdomain part, not ".duckdns.org".
  Example: DUCKDNS_DOMAIN=hellokitty-park means hellokitty-park.duckdns.org.
USAGE
}

if [[ "${1:-}" == "-h" || "${1:-}" == "--help" ]]; then
  usage
  exit 0
fi

: "${DUCKDNS_DOMAIN:?Set DUCKDNS_DOMAIN, for example hellokitty-park}"
: "${DUCKDNS_TOKEN:?Set DUCKDNS_TOKEN from your DuckDNS account page}"

ip="${DUCKDNS_IP:-}"
url="https://www.duckdns.org/update?domains=${DUCKDNS_DOMAIN}&token=${DUCKDNS_TOKEN}"

if [[ -n "$ip" ]]; then
  url="${url}&ip=${ip}"
fi

result="$(curl -fsS "$url")"

if [[ "$result" != "OK" ]]; then
  echo "DuckDNS update failed: $result" >&2
  exit 1
fi

echo "DuckDNS updated: ${DUCKDNS_DOMAIN}.duckdns.org"
