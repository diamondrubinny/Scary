// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

/**
 * Brother night in a browser (docs/BROTHER_NIGHT_PLAN.md, section 12): Real-Debrid and TorBox do not answer web pages
 * of other sites (CORS), so the friend's page asks them through here. Only the few requests below exist, each with
 * every value checked and the request to the service built here (never passed through as it came), to two fixed
 * addresses. The friend's own token comes in the Authorization header, is used for that one request, and is never
 * kept or logged. The video itself never goes through here: the page plays it from the service directly.
 */

export interface Upstreams {
  realDebrid: string;
  torBox: string;
}

export const UPSTREAMS: Upstreams = {
  realDebrid: "https://api.real-debrid.com/rest/1.0",
  torBox: "https://api.torbox.app/v1/api",
};

/** A request to make to the service, built from checked values. */
export interface Call {
  method: "GET" | "POST";
  url: string;
  /** The service's form, already encoded; with its content type. */
  body?: string;
  contentType?: string;
}

const TOKEN = /^[A-Za-z0-9_\-.]{16,256}$/;
const HASH = /^[0-9a-fA-F]{40}$/;
const RD_ID = /^[A-Za-z0-9]{1,32}$/;
const RD_FILES = /^(all|\d{1,6}(,\d{1,6}){0,199})$/;
const RD_LINK = /^https:\/\/(real-debrid\.com|rdeb\.io)\/d\/[A-Za-z0-9]{1,64}$/;
const BOUNDARY = "scaryTogether7f3a9c1e5b";

/** The token from an "Authorization: Bearer …" header; null when there is none or it cannot be one. */
export function tokenOf(header: unknown): string | null {
  if (typeof header !== "string") return null;
  const match = /^Bearer (\S+)$/.exec(header);
  return match && TOKEN.test(match[1]!) ? match[1]! : null;
}

function str(value: unknown, pattern: RegExp): string | null {
  return typeof value === "string" && pattern.test(value) ? value : null;
}

function int(value: unknown, max: number): number | null {
  return typeof value === "number" && Number.isInteger(value) && value >= 0 && value <= max ? value : null;
}

function form(fields: Record<string, string>): string {
  return Object.entries(fields)
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
    .join("&");
}

/**
 * The service request for [service]/[action] with [params], or null when the action does not exist or a value breaks
 * a rule. [token] is only needed by TorBox's link request, whose address carries it (the API takes it nowhere else).
 */
export function build(service: string, action: string, params: Record<string, unknown>, token: string, up: Upstreams = UPSTREAMS): Call | null {
  if (service === "rd") {
    const rd = up.realDebrid;
    switch (action) {
      case "user":
        return { method: "GET", url: `${rd}/user` };
      case "torrents":
        return { method: "GET", url: `${rd}/torrents?limit=100` };
      case "info": {
        const id = str(params.id, RD_ID);
        return id ? { method: "GET", url: `${rd}/torrents/info/${id}` } : null;
      }
      case "add": {
        const hash = str(params.hash, HASH);
        if (!hash) return null;
        return { method: "POST", url: `${rd}/torrents/addMagnet`, body: form({ magnet: `magnet:?xt=urn:btih:${hash.toLowerCase()}` }), contentType: "application/x-www-form-urlencoded" };
      }
      case "select": {
        const id = str(params.id, RD_ID);
        const files = str(params.files, RD_FILES);
        if (!id || !files) return null;
        return { method: "POST", url: `${rd}/torrents/selectFiles/${id}`, body: form({ files }), contentType: "application/x-www-form-urlencoded" };
      }
      case "unrestrict": {
        const link = str(params.link, RD_LINK);
        return link ? { method: "POST", url: `${rd}/unrestrict/link`, body: form({ link }), contentType: "application/x-www-form-urlencoded" } : null;
      }
      case "transcode": {
        const id = str(params.id, RD_ID);
        return id ? { method: "GET", url: `${rd}/streaming/transcode/${id}` } : null;
      }
      default:
        return null;
    }
  }
  if (service === "tb") {
    const tb = up.torBox;
    switch (action) {
      case "user":
        return { method: "GET", url: `${tb}/user/me` };
      case "torrents":
        return { method: "GET", url: `${tb}/torrents/mylist?limit=500&bypass_cache=true` };
      case "torrent": {
        const id = int(params.id, 4_000_000_000_000);
        return id === null ? null : { method: "GET", url: `${tb}/torrents/mylist?id=${id}&bypass_cache=true` };
      }
      case "add": {
        const hash = str(params.hash, HASH);
        if (!hash) return null;
        const magnet = `magnet:?xt=urn:btih:${hash.toLowerCase()}`;
        const body = [["magnet", magnet], ["allow_zip", "false"]]
          .map(([name, value]) => `--${BOUNDARY}\r\nContent-Disposition: form-data; name="${name}"\r\n\r\n${value}\r\n`)
          .join("") + `--${BOUNDARY}--\r\n`;
        return { method: "POST", url: `${tb}/torrents/createtorrent`, body, contentType: `multipart/form-data; boundary=${BOUNDARY}` };
      }
      case "link": {
        const torrent = int(params.torrent, 4_000_000_000_000);
        const file = int(params.file, 1_000_000);
        if (torrent === null || file === null || !TOKEN.test(token)) return null;
        return { method: "GET", url: `${tb}/torrents/requestdl?token=${token}&torrent_id=${torrent}&file_id=${file}` };
      }
      default:
        return null;
    }
  }
  return null;
}

/** The most of a service's answer passed back to the page. */
export const MAX_ANSWER_BYTES = 4 * 1024 * 1024;

/** Makes [call] with [token]; the service's status and body, or null when it could not be reached in time. */
export async function forward(call: Call, token: string, timeoutMs = 20_000): Promise<{ status: number; body: string } | null> {
  const headers: Record<string, string> = { Authorization: `Bearer ${token}`, Accept: "application/json" };
  if (call.contentType) headers["Content-Type"] = call.contentType;
  try {
    const response = await fetch(call.url, {
      method: call.method,
      headers,
      body: call.body,
      redirect: "error",
      signal: AbortSignal.timeout(timeoutMs),
    });
    const length = Number(response.headers.get("content-length") ?? "0");
    if (length > MAX_ANSWER_BYTES) return { status: 502, body: '{"error":"too_big"}' };
    const body = await response.text();
    if (Buffer.byteLength(body, "utf8") > MAX_ANSWER_BYTES) return { status: 502, body: '{"error":"too_big"}' };
    return { status: response.status, body };
  } catch {
    // Never the address or the token in a log: only that it failed.
    return null;
  }
}
