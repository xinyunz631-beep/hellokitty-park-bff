#!/usr/bin/env bash
set -euo pipefail

ip_to_sslip_label() {
  local ip="$1"
  printf '%s' "$ip" | tr '.' '-'
}

detect_lan_ip() {
  ipconfig getifaddr en0 2>/dev/null \
    || ipconfig getifaddr en1 2>/dev/null \
    || true
}

detect_public_ip() {
  curl -fsS --max-time 5 https://api.ipify.org 2>/dev/null || true
}

print_urls() {
  local title="$1"
  local ip="$2"
  local note="$3"

  if [[ -z "$ip" ]]; then
    return
  fi

  local label
  label="$(ip_to_sslip_label "$ip")"

  printf '\n%s (%s)%s\n' "$title" "$ip" "$note"
  printf '  BFF:           http://bff.%s.sslip.io:8080\n' "$label"
  printf '  Order:         http://order.%s.sslip.io:8081\n' "$label"
  printf '  Promotion:     http://promotion.%s.sslip.io:8082\n' "$label"
  printf '  Member:        http://member.%s.sslip.io:8083\n' "$label"
  printf '  Pay:           http://pay.%s.sslip.io:8084\n' "$label"
  printf '  Menu:          http://menu.%s.sslip.io:8085\n' "$label"
  printf '  Admin Config:  http://admin-config.%s.sslip.io:8086\n' "$label"
  printf '  XXL-JOB Svc:   http://xxl-job.%s.sslip.io:8087\n' "$label"
  printf '  XXL-JOB Admin: http://xxl-job-admin.%s.sslip.io:8088/xxl-job-admin\n' "$label"
  printf '  Nacos UI:      http://nacos.%s.sslip.io:18848\n' "$label"
  printf '  RabbitMQ UI:   http://rabbitmq.%s.sslip.io:15672\n' "$label"
}

lan_ip="${LAN_IP:-$(detect_lan_ip)}"
public_ip="${PUBLIC_IP:-$(detect_public_ip)}"

cat <<'HEADER'
HelloKitty local test domains

These domains are powered by sslip.io. No registration is required.
They resolve back to the embedded IP address.
HEADER

print_urls "Local machine" "127.0.0.1" " - use on this Mac"
print_urls "LAN" "$lan_ip" " - use from phone or another device on the same Wi-Fi"
print_urls "Public IP" "$public_ip" " - requires router port forwarding and firewall rules"

cat <<'FOOTER'

Tip:
  For same-Wi-Fi access, start Spring services on 0.0.0.0 or make sure they are reachable from the LAN.
  For public HTTPS callbacks, use DuckDNS plus port forwarding, or a tunnel service.
FOOTER
