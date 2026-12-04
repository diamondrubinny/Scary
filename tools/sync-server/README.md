<!--
SPDX-License-Identifier: Apache-2.0
Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.
-->
# SCARY sync relay (Brother night)

Relays play, pause, jumps and positions between TVs watching the same film together, and, for "Choose together", the list of films and which of them each side wants: IMDb ids only (`docs/BROTHER_NIGHT_PLAN.md`).
It holds rooms in memory only: no database, nothing written to disk, nothing about a room logged. No film, link,
account or file goes through it.

## Why not on GitHub

A relay has to stay connected to both TVs for the whole evening. GitHub Pages serves static files only, and a GitHub
Actions job is a build that ends; neither keeps a live connection open for viewers. So the code lives here, in the
repository, and runs on a server of your own.

## Install in one go

`install.sh` does every step below on an Ubuntu or Debian server, as root, and checks each one: the DNS name, Node 18
or newer, the code in its own user, the service, nginx, the certificate and the check from outside. Run it again to
update; it keeps what is already set up.

```bash
sudo bash install.sh                 # for sync.scary.network
sudo bash install.sh other.name      # or another name pointing at the server
```

## Install by hand (Ubuntu, Node 18 or newer: `apt-get install -y nodejs npm` gives 18 on 24.04)

Run as root on the server. It needs a DNS name pointing at the server; the example uses `sync.scary.network`.

```bash
# 1. The code, in its own user, without root rights.
useradd --system --home /opt/scary-sync --shell /usr/sbin/nologin scary-sync || true
mkdir -p /opt/scary-sync && cd /opt/scary-sync
curl -fsSL https://codeload.github.com/diamondrubinny/Scary/tar.gz/main | tar -xz --strip-components=3 Scary-main/tools/sync-server
npm ci --no-audit --no-fund && npm run build && npm prune --omit=dev
chown -R scary-sync:scary-sync /opt/scary-sync

# 2. A service that starts with the server and restarts when it stops.
cat > /etc/systemd/system/scary-sync.service <<'UNIT'
[Unit]
Description=SCARY sync relay (Brother night)
After=network.target

[Service]
User=scary-sync
WorkingDirectory=/opt/scary-sync
Environment=PORT=9180 HOST=127.0.0.1
ExecStart=/usr/bin/node dist/src/main.js
Restart=always
NoNewPrivileges=true
ProtectSystem=strict
ProtectHome=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
UNIT
systemctl daemon-reload && systemctl enable --now scary-sync
curl -s http://127.0.0.1:9180/health   # prints: ok
```

```bash
# 3. A certificate for the name (a DNS A record for sync.scary.network must point at this server first).
certbot certonly --nginx -d sync.scary.network
```

```nginx
# 4. /etc/nginx/conf.d/sync.conf: HTTPS in front of it.
server {
    listen 443 ssl;
    server_name sync.scary.network;
    ssl_certificate     /etc/letsencrypt/live/sync.scary.network/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/sync.scary.network/privkey.pem;

    location = /sync {
        proxy_pass http://127.0.0.1:9180;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header X-Real-IP $remote_addr;
        proxy_read_timeout 120s;
    }
    location = /health { proxy_pass http://127.0.0.1:9180; }
    location / { return 404; }
    # No access log for this site: the relay keeps nothing about who watched what.
    access_log off;
}
```

Then `nginx -t && systemctl reload nginx`, and `curl -s https://sync.scary.network/health` prints `ok`.

## Limits (src/server.ts, DEFAULTS)

| What | Default |
|---|---|
| TVs in a room | 2 |
| Rooms at once | 2,000 |
| A room closes after | 6 hours |
| Rooms one address may make | 5 a minute |
| Codes one address may try | 10 a minute |
| Messages one TV may send | 20 a second (more closes it) |
| Largest message | 1 KB |

## Develop

```bash
npm ci && npm test
```


## The page for a friend without SCARY (`/together`)

A friend with an iPhone, an iPad, a Mac or an Apple TV (which has no browser) joins from a phone's browser at
`https://<relay>/together`, or by scanning the QR code on the host's TV (the code travels after `#`, so no server sees
it in an address). They connect their own Real-Debrid or TorBox account with its API key, choose the film together,
play it from their own account, and press AirPlay to watch on the Apple TV; play, pause and jumps stay in step.

- Real-Debrid and TorBox do not answer other sites' pages (CORS), so the page reaches the friend's account through the
  relay: `POST /api/rd|tb/<action>` (`src/proxy.ts`). Only a short list of requests exists, every value is checked, and
  the request to the service is built by the relay. The key is used for that request and never kept or logged.
- The video never goes through the relay: the browser plays it from the service (Real-Debrid's HLS stream on Safari).
- `web/index.html`, `web/style.css` and `web/src/app.ts` (built to `dist/web/app.js`), served with a strict CSP.
- After updating, run `install.sh` again: it also points nginx at the page and the account requests.
