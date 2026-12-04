#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
# Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
# Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
#
# Installs the Brother night relay (README.md) on an Ubuntu or Debian server, as root:
#   sudo bash install.sh            (name: sync.scary.network)
#   sudo bash install.sh other.name (another name pointing at this server)
# Safe to run again: it updates the code and keeps what is already set up.
set -euo pipefail

NAME="${1:-sync.scary.network}"
DIR=/opt/scary-sync
PORT=9180

say() { printf '\n== %s\n' "$*"; }
fail() { printf '\n!! %s\n' "$*" >&2; exit 1; }

[ "$(id -u)" -eq 0 ] || fail "Run as root: sudo bash install.sh"
command -v apt-get >/dev/null || fail "This script is for Ubuntu or Debian (apt-get)."

say "1/7 The name $NAME must point at this server"
apt-get update -qq
apt-get install -y -qq curl ca-certificates dnsutils iproute2 >/dev/null
# This server's own address, read locally (no outside service is asked).
HERE="$(ip -4 route get 1.1.1.1 2>/dev/null | grep -oP 'src \K[0-9.]+' || true)"
THERE="$(dig +short A "$NAME" | tail -n1)"
echo "This server: ${HERE:-unknown}   $NAME: ${THERE:-no address yet}"
[ -n "$THERE" ] || fail "$NAME has no address yet. Add a DNS A record for it with this server's IP (${HERE:-see your hosting panel}), wait a few minutes, run again."
if [ -n "$HERE" ] && [ "$HERE" != "$THERE" ]; then
  echo "Note: $NAME points at $THERE, and this server reads its own address as $HERE."
  echo "      Behind a hosting provider's NAT that can be fine; if the certificate step fails, fix the DNS record."
fi

say "2/7 Node.js 18 or newer"
NODE_MAJOR="$(node -v 2>/dev/null | sed -E 's/^v([0-9]+).*/\1/' || echo 0)"
if [ "${NODE_MAJOR:-0}" -lt 18 ]; then
  apt-get install -y -qq nodejs npm >/dev/null || true
  NODE_MAJOR="$(node -v 2>/dev/null | sed -E 's/^v([0-9]+).*/\1/' || echo 0)"
fi
if [ "${NODE_MAJOR:-0}" -lt 18 ]; then
  # The distribution's Node is too old (Ubuntu 22.04 and older): NodeSource's Node 20.
  curl -fsSL https://deb.nodesource.com/setup_20.x | bash - >/dev/null
  apt-get install -y -qq nodejs >/dev/null
fi
echo "node $(node -v), npm $(npm -v)"

say "3/7 The relay's code, in its own user without root rights"
id scary-sync >/dev/null 2>&1 || useradd --system --home "$DIR" --shell /usr/sbin/nologin scary-sync
mkdir -p "$DIR"
TMP="$(mktemp -d)"
curl -fsSL https://codeload.github.com/diamondrubinny/Scary/tar.gz/main | tar -xz -C "$TMP" --strip-components=3 Scary-main/tools/sync-server
rm -rf "$DIR"/src "$DIR"/test "$DIR"/dist "$DIR"/web
cp -a "$TMP"/. "$DIR"/
rm -rf "$TMP"
cd "$DIR"
npm ci --no-audit --no-fund --loglevel=error
npm run build --silent
npm prune --omit=dev --no-audit --no-fund --loglevel=error
chown -R scary-sync:scary-sync "$DIR"

say "4/7 A service that starts with the server"
cat > /etc/systemd/system/scary-sync.service <<UNIT
[Unit]
Description=SCARY sync relay (Brother night)
After=network.target

[Service]
User=scary-sync
WorkingDirectory=$DIR
Environment=PORT=$PORT HOST=127.0.0.1
ExecStart=$(command -v node) dist/src/main.js
Restart=always
NoNewPrivileges=true
ProtectSystem=strict
ProtectHome=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
UNIT
systemctl daemon-reload
systemctl enable scary-sync >/dev/null 2>&1
systemctl restart scary-sync
sleep 2
[ "$(curl -fsS "http://127.0.0.1:$PORT/health" || true)" = "ok" ] || { journalctl -u scary-sync -n 30 --no-pager; fail "The relay did not start (log above)."; }
echo "relay: ok on 127.0.0.1:$PORT"

say "5/7 nginx and a certificate for $NAME"
apt-get install -y -qq nginx certbot python3-certbot-nginx >/dev/null
if command -v ufw >/dev/null && ufw status | grep -q "Status: active"; then ufw allow 'Nginx Full' >/dev/null; fi
systemctl enable --now nginx >/dev/null 2>&1
CERT="/etc/letsencrypt/live/$NAME/fullchain.pem"
if [ ! -f "$CERT" ]; then
  certbot certonly --nginx -d "$NAME" --non-interactive --agree-tos --register-unsafely-without-email
fi

say "6/7 HTTPS in front of the relay"
# A hosting panel (HestiaCP and the like) makes nginx listen on the server's own address (IP:443). nginx then picks
# among those sites only, and never reaches a plain "listen 443" one: the panel's self-signed default answers instead.
# So this site also listens on that address when it is one of this server's own.
LISTEN_IP=""
if [ -n "$THERE" ] && ip -4 addr show | grep -qw "inet $THERE"; then LISTEN_IP="    listen $THERE:443 ssl;"; fi
cat > "/etc/nginx/conf.d/scary-sync.conf" <<NGINX
server {
    listen 443 ssl;
$LISTEN_IP
    server_name $NAME;
    ssl_certificate     /etc/letsencrypt/live/$NAME/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/$NAME/privkey.pem;

    location = /sync {
        proxy_pass http://127.0.0.1:$PORT;
        proxy_http_version 1.1;
        proxy_set_header Upgrade \$http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_read_timeout 120s;
    }
    # The health check, the Brother night page for a friend without SCARY (/together), and its account requests
    # (/api/…, small, checked by the relay). Anything else gets the relay's 404.
    location / {
        proxy_pass http://127.0.0.1:$PORT;
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        client_max_body_size 8k;
        proxy_read_timeout 30s;
    }
    # No access log for this site: the relay keeps nothing about who watched what.
    access_log off;
}
NGINX
nginx -t
systemctl reload nginx

say "7/7 Check from outside"
sleep 1
if [ "$(curl -fsS "https://$NAME/health" || true)" = "ok" ]; then
  echo "Done: https://$NAME/health answers ok. Brother night works on the TVs."
else
  fail "https://$NAME/health does not answer ok yet. Send this screen."
fi
