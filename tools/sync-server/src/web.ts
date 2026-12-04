// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

/**
 * The Brother night page for a friend without SCARY (docs/BROTHER_NIGHT_PLAN.md, section 12): three files, read once
 * at start, served with a strict Content-Security-Policy. No cookie, no analytics, nothing from another site but the
 * film posters (Cinemeta, the same library SCARY uses) and the friend's own video.
 */

import { readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import type { ServerResponse } from "node:http";

interface Asset {
  type: string;
  body: Buffer;
}

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), "../..");

function read(path: string): Buffer | null {
  try {
    return readFileSync(resolve(ROOT, path));
  } catch {
    return null;
  }
}

/** The page's files, by the path they are served at; a file missing from the build is simply not served. */
export function loadAssets(): Map<string, Asset> {
  const assets = new Map<string, Asset>();
  const add = (path: string, file: string, type: string) => {
    const body = read(file);
    if (body) assets.set(path, { type, body });
  };
  add("/together", "web/index.html", "text/html; charset=utf-8");
  add("/together/style.css", "web/style.css", "text/css; charset=utf-8");
  add("/together/app.js", "dist/web/app.js", "text/javascript; charset=utf-8");
  return assets;
}

/** Where the page may connect: this server (its WebSocket too) and Cinemeta for the film's details. */
export const CINEMETA = "https://v3-cinemeta.strem.io";

const HOST = /^[a-z0-9.-]{1,253}(:\d{1,5})?$/;

/** The policy for the page served under [host] (the request's own, checked; "'self'" alone when it is odd). */
export function policy(host: unknown): string {
  const self = typeof host === "string" && HOST.test(host.toLowerCase()) ? ` wss://${host.toLowerCase()}` : "";
  return [
    "default-src 'none'",
    "script-src 'self'",
    "style-src 'self'",
    "img-src 'self' https: data:",
    // The video comes from the friend's own service (its download and streaming hosts vary), over HTTPS only.
    "media-src https: blob:",
    `connect-src 'self'${self} ${CINEMETA}`,
    "manifest-src 'none'",
    "base-uri 'none'",
    "form-action 'none'",
    "frame-ancestors 'none'",
  ].join("; ");
}

export function serve(response: ServerResponse, asset: Asset, host: unknown): void {
  response.writeHead(200, {
    "Content-Type": asset.type,
    "Content-Length": asset.body.length,
    "Content-Security-Policy": policy(host),
    "X-Content-Type-Options": "nosniff",
    "Referrer-Policy": "no-referrer",
    "X-Frame-Options": "DENY",
    "Permissions-Policy": "camera=(), microphone=(), geolocation=(), payment=(), usb=()",
    "Cross-Origin-Opener-Policy": "same-origin",
    "Strict-Transport-Security": "max-age=31536000",
    "Cache-Control": "no-cache",
  });
  response.end(asset.body);
}
