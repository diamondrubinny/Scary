// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

import assert from "node:assert/strict";
import { createServer, type Server } from "node:http";
import type { AddressInfo } from "node:net";
import { after, before, describe, it } from "node:test";
import { build, tokenOf } from "../src/proxy.js";
import { createRelay, type Relay } from "../src/server.js";
import { policy } from "../src/web.js";

const TOKEN = "ABCDEFGHIJKLMNOPQRSTUVWX12345678";
const HASH = "0123456789abcdef0123456789abcdef01234567";

describe("account requests", () => {
  it("are only the listed ones, with every value checked", () => {
    assert.equal(tokenOf(`Bearer ${TOKEN}`), TOKEN);
    assert.equal(tokenOf("Bearer short"), null);
    assert.equal(tokenOf(`Basic ${TOKEN}`), null);

    assert.deepEqual(build("rd", "info", { id: "ABC123" }, TOKEN), { method: "GET", url: "https://api.real-debrid.com/rest/1.0/torrents/info/ABC123" });
    assert.equal(build("rd", "add", { hash: HASH.toUpperCase() }, TOKEN)?.body, `magnet=${encodeURIComponent(`magnet:?xt=urn:btih:${HASH}`)}`);
    assert.equal(build("rd", "select", { id: "ABC", files: "1,2,3" }, TOKEN)?.body, "files=1%2C2%2C3");
    assert.ok(build("rd", "unrestrict", { link: "https://real-debrid.com/d/ABCDEF" }, TOKEN));
    assert.ok(build("tb", "link", { torrent: 5, file: 0 }, TOKEN)?.url.includes(`token=${TOKEN}`));
    for (const [service, action, params] of [
      ["rd", "delete", {}],
      ["rd", "info", { id: "../user" }],
      ["rd", "add", { hash: "magnet:?xt=urn:btih:x&tr=http://evil" }],
      ["rd", "select", { id: "A", files: "all;rm" }],
      ["rd", "unrestrict", { link: "https://evil.example/d/ABC" }],
      ["tb", "torrent", { id: -1 }],
      ["tb", "link", { torrent: 1.5, file: 0 }],
      ["xx", "user", {}],
    ] as const) {
      assert.equal(build(service, action, params as Record<string, unknown>, TOKEN), null, `${service}/${action}`);
    }
  });

  it("let the page talk only to this server, its WebSocket and Cinemeta", () => {
    const p = policy("sync.example.net");
    assert.match(p, /script-src 'self'/);
    assert.match(p, /connect-src 'self' wss:\/\/sync\.example\.net https:\/\/v3-cinemeta\.strem\.io/);
    assert.match(p, /frame-ancestors 'none'/);
    assert.doesNotMatch(policy("evil.net; script-src *"), /evil/);
  });
});

describe("account requests through the relay", () => {
  let relay: Relay;
  let upstream: Server;
  let base = "";
  const seen: { url: string; auth: string | undefined; body: string }[] = [];

  before(async () => {
    upstream = createServer((request, response) => {
      let body = "";
      request.on("data", (c) => (body += c));
      request.on("end", () => {
        seen.push({ url: request.url ?? "", auth: request.headers.authorization, body });
        response.writeHead(200, { "Content-Type": "application/json" }).end('{"id":"ABC","uri":"x"}');
      });
    });
    await new Promise<void>((resolve) => upstream.listen(0, "127.0.0.1", resolve));
    const up = `http://127.0.0.1:${(upstream.address() as AddressInfo).port}`;
    relay = createRelay({ trustProxy: false, pingEveryMs: 60_000, accountCallsPerMinute: 5, upstreams: { realDebrid: `${up}/rd`, torBox: `${up}/tb` } });
    await new Promise<void>((resolve) => relay.http.listen(0, "127.0.0.1", resolve));
    base = `http://127.0.0.1:${(relay.http.address() as AddressInfo).port}`;
  });

  after(async () => {
    await relay.close();
    await new Promise<void>((resolve) => upstream.close(() => resolve()));
  });

  const call = (path: string, init: { body?: unknown; headers?: Record<string, string> } = {}) =>
    fetch(base + path, {
      method: "POST",
      headers: { "X-Scary": "1", Authorization: `Bearer ${TOKEN}`, "Content-Type": "application/json", ...init.headers },
      body: init.body === undefined ? undefined : JSON.stringify(init.body),
    });

  it("passes the friend's own request on, built here, and the answer back", async () => {
    const response = await call("/api/rd/add", { body: { hash: HASH } });
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { id: "ABC", uri: "x" });
    const last = seen.at(-1)!;
    assert.equal(last.url, "/rd/torrents/addMagnet");
    assert.equal(last.auth, `Bearer ${TOKEN}`);
    assert.equal(last.body, `magnet=${encodeURIComponent(`magnet:?xt=urn:btih:${HASH}`)}`);
  });

  it("serves the page with its policy, and nothing it does not know", async () => {
    const page = await fetch(base + "/together", { headers: { Host: "sync.example.net" } });
    assert.equal(page.status, 200);
    assert.match(page.headers.get("content-type") ?? "", /text\/html/);
    assert.match(page.headers.get("content-security-policy") ?? "", /default-src 'none'/);
    assert.equal(page.headers.get("x-frame-options"), "DENY");
    assert.match(await page.text(), /together\/app\.js/);
    assert.equal((await fetch(base + "/together/app.js")).status, 200);
    assert.equal((await fetch(base + "/together/../package.json")).status, 404);
    assert.equal((await fetch(base + "/api/rd/user")).status, 404, "a GET is no account request");
  });

  it("refuses other sites, missing tokens, unknown requests, and too many", async () => {
    assert.equal((await call("/api/rd/user", { headers: { "X-Scary": "" } })).status, 403);
    assert.equal((await call("/api/rd/user", { headers: { "Sec-Fetch-Site": "cross-site" } })).status, 403);
    assert.equal((await call("/api/rd/user", { headers: { Authorization: "" } })).status, 401);
    assert.equal((await call("/api/rd/delete")).status, 400);
    assert.equal((await call("/api/rd/info", { body: { id: "../../user" } })).status, 400);
    // Five a minute here: the first call above and the last three were counted (what is refused as another
    // site's never is); the fifth goes through, the sixth is turned away without reaching the service.
    assert.equal((await call("/api/rd/user")).status, 200);
    const reached = seen.length;
    assert.equal((await call("/api/rd/user")).status, 429);
    assert.equal(seen.length, reached);
  });
});
