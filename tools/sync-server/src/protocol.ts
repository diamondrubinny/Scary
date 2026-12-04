// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

/**
 * Brother night's messages (docs/BROTHER_NIGHT_PLAN.md), as the TV sends them and as the server relays them. The
 * same rules are in core's SyncProtocol.kt; keep the two in step. Everything that arrives is checked here: a message
 * that breaks a rule is dropped, never relayed.
 */

import { randomInt } from "node:crypto";

/** Letters and digits that read and type well on a remote: no 0/O, 1/I/L. */
export const CODE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
export const CODE_LENGTH = 8;
const CODE = new RegExp(`^[${CODE_ALPHABET}]{${CODE_LENGTH}}$`);
const IMDB = /^tt\d{7,9}$/;
const HASH = /^[0-9a-f]{40}$/;
/** Twelve hours: no film is longer. */
const MAX_POSITION_MS = 12 * 60 * 60 * 1000;
const MAX_NAME = 24;
const MAX_TITLE = 120;
export const MAX_MESSAGE_BYTES = 1024;
/** Films in one list to choose from, and wanted of it ("Choose together"). */
export const MAX_PICKS = 30;

export interface Film {
  imdb: string;
  title?: string;
  /** The release the host plays (its info-hash), offered to the friend only to choose. */
  hash?: string;
}

/** What a TV may send. */
export type Incoming =
  /** Without a film: a room where the film is chosen together (candidates, likes, choose). */
  | { t: "create"; name: string; film?: Film }
  | { t: "join"; code: string; name: string }
  | { t: "ready" }
  | { t: "play"; at: number }
  | { t: "pause"; at: number }
  | { t: "seek"; to: number }
  | { t: "position"; at: number; playing: boolean }
  | { t: "buffering" }
  | { t: "leave" }
  | { t: "candidates"; ids: string[] }
  | { t: "likes"; ids: string[] }
  | { t: "choose"; film: Film };

/** What the server sends. */
export type Outgoing =
  | { t: "created"; code: string }
  | { t: "joined"; film?: Film; names: string[] }
  | { t: "peer_joined"; name: string }
  | { t: "peer_left"; name: string }
  | { t: "relay"; from: string; m: Incoming }
  | { t: "error"; e: ErrorCode };

export type ErrorCode = "bad_message" | "no_room" | "full" | "too_many" | "not_in_room";

export function newCode(): string {
  let code = "";
  for (let i = 0; i < CODE_LENGTH; i++) code += CODE_ALPHABET[randomInt(CODE_ALPHABET.length)];
  return code;
}

/** A code as the viewer typed it: spaces and dashes gone, upper case; null when it cannot be one. */
export function normalizeCode(text: unknown): string | null {
  if (typeof text !== "string" || text.length > 32) return null;
  const code = text.replace(/[\s-]/g, "").toUpperCase();
  return CODE.test(code) ? code : null;
}

/** One line of plain text: no control or direction-override characters, trimmed, at most [max] characters. */
export function cleanText(value: unknown, max: number): string | null {
  if (typeof value !== "string") return null;
  const text = Array.from(value)
    .filter((c) => !/[\p{Cc}\p{Cf}]/u.test(c))
    .join("")
    .replace(/\s+/g, " ")
    .trim();
  return text.length > 0 && text.length <= max ? text : null;
}

function position(value: unknown): number | null {
  return typeof value === "number" && Number.isInteger(value) && value >= 0 && value <= MAX_POSITION_MS ? value : null;
}

function film(value: unknown): Film | null {
  if (typeof value !== "object" || value === null) return null;
  const v = value as Record<string, unknown>;
  if (typeof v.imdb !== "string" || !IMDB.test(v.imdb)) return null;
  const out: Film = { imdb: v.imdb };
  if (v.title !== undefined) {
    const title = cleanText(v.title, MAX_TITLE);
    if (title === null) return null;
    out.title = title;
  }
  if (v.hash !== undefined) {
    if (typeof v.hash !== "string" || !HASH.test(v.hash.toLowerCase())) return null;
    out.hash = v.hash.toLowerCase();
  }
  return out;
}

/** IMDb ids, each once, at most [MAX_PICKS]; null when anything breaks a rule. */
function ids(value: unknown): string[] | null {
  if (!Array.isArray(value) || value.length > MAX_PICKS) return null;
  if (!value.every((id) => typeof id === "string" && IMDB.test(id))) return null;
  return new Set(value).size === value.length ? (value as string[]) : null;
}

/** [raw] as a message, or null when it breaks any rule. Unknown fields are dropped, never passed on. */
export function parse(raw: string): Incoming | null {
  if (Buffer.byteLength(raw, "utf8") > MAX_MESSAGE_BYTES) return null;
  let value: unknown;
  try {
    value = JSON.parse(raw);
  } catch {
    return null;
  }
  if (typeof value !== "object" || value === null || Array.isArray(value)) return null;
  const m = value as Record<string, unknown>;
  switch (m.t) {
    case "create": {
      const name = cleanText(m.name, MAX_NAME);
      if (name === null) return null;
      if (m.film === undefined) return { t: "create", name };
      const f = film(m.film);
      return f !== null ? { t: "create", name, film: f } : null;
    }
    case "join": {
      const code = normalizeCode(m.code);
      const name = cleanText(m.name, MAX_NAME);
      return code !== null && name !== null ? { t: "join", code, name } : null;
    }
    case "ready":
    case "buffering":
    case "leave":
      return { t: m.t };
    case "play":
    case "pause": {
      const at = position(m.at);
      return at === null ? null : { t: m.t, at };
    }
    case "seek": {
      const to = position(m.to);
      return to === null ? null : { t: "seek", to };
    }
    case "position": {
      const at = position(m.at);
      return at === null || typeof m.playing !== "boolean" ? null : { t: "position", at, playing: m.playing };
    }
    case "candidates":
    case "likes": {
      const list = ids(m.ids);
      return list === null ? null : { t: m.t, ids: list };
    }
    case "choose": {
      const f = film(m.film);
      return f === null ? null : { t: "choose", film: f };
    }
    default:
      return null;
  }
}
