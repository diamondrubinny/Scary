// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

/**
 * Brother night's relay (docs/BROTHER_NIGHT_PLAN.md). It holds rooms in memory only: a room is a code and the TVs in
 * it, and what one TV says (play, pause, a jump, where it is) is passed to the others. No film, link, account or file
 * goes through it, nothing is written to disk, and nothing about a room is logged. It listens on the loopback address
 * only, behind a web server that gives it HTTPS (README.md).
 */

import { createServer, type IncomingMessage, type Server } from "node:http";
import { WebSocketServer, type WebSocket } from "ws";
import { MAX_MESSAGE_BYTES, newCode, parse, type ErrorCode, type Film, type Incoming, type Outgoing } from "./protocol.js";

export interface Options {
  /** TVs in one room: the host and their friends. */
  maxMembers: number;
  maxRooms: number;
  /** A room closes this long after it was made, whatever is happening in it. */
  roomLifetimeMs: number;
  /** Rooms one address may make, and codes it may try, per minute. */
  createsPerMinute: number;
  joinsPerMinute: number;
  /** Messages one TV may send per second; more close its connection. */
  messagesPerSecond: number;
  /** How often a silent connection is asked whether it is still there. */
  pingEveryMs: number;
  /** Whether to read the viewer's address from X-Real-IP (only behind the web server, which sets it). */
  trustProxy: boolean;
  now: () => number;
}

export const DEFAULTS: Options = {
  maxMembers: 2,
  maxRooms: 2000,
  roomLifetimeMs: 6 * 60 * 60 * 1000,
  createsPerMinute: 5,
  joinsPerMinute: 10,
  messagesPerSecond: 20,
  pingEveryMs: 30_000,
  trustProxy: true,
  now: () => Date.now(),
};

interface Member {
  socket: WebSocket;
  name: string;
  alive: boolean;
  room: Room | null;
  sent: number[];
}

interface Room {
  code: string;
  /** Null while the film is being chosen together; set by "choose". */
  film: Film | null;
  members: Set<Member>;
  closesAt: number;
}

/** Counts of recent attempts per address, for the per-minute limits. */
class Limiter {
  private readonly seen = new Map<string, number[]>();

  constructor(private readonly perMinute: number, private readonly now: () => number) {}

  allow(key: string): boolean {
    const now = this.now();
    const recent = (this.seen.get(key) ?? []).filter((at) => now - at < 60_000);
    if (recent.length >= this.perMinute) {
      this.seen.set(key, recent);
      return false;
    }
    recent.push(now);
    this.seen.set(key, recent);
    return true;
  }

  sweep(): void {
    const now = this.now();
    for (const [key, times] of this.seen) if (times.every((at) => now - at >= 60_000)) this.seen.delete(key);
  }
}

export interface Relay {
  http: Server;
  close: () => Promise<void>;
  roomCount: () => number;
}

export function createRelay(options: Partial<Options> = {}): Relay {
  const o: Options = { ...DEFAULTS, ...options };
  const rooms = new Map<string, Room>();
  const members = new Map<WebSocket, Member>();
  const creates = new Limiter(o.createsPerMinute, o.now);
  const joins = new Limiter(o.joinsPerMinute, o.now);

  const http = createServer((request, response) => {
    // Only a health check over plain HTTP; everything else is the WebSocket.
    if (request.url === "/health") {
      response.writeHead(200, { "Content-Type": "text/plain", "Cache-Control": "no-store" }).end("ok");
    } else {
      response.writeHead(404, { "Content-Type": "text/plain" }).end("not found");
    }
  });
  const wss = new WebSocketServer({ server: http, path: "/sync", maxPayload: MAX_MESSAGE_BYTES, perMessageDeflate: false });

  function addressOf(request: IncomingMessage): string {
    const header = request.headers["x-real-ip"];
    if (o.trustProxy && typeof header === "string" && header.length <= 64) return header;
    return request.socket.remoteAddress ?? "unknown";
  }

  function send(member: Member, message: Outgoing): void {
    if (member.socket.readyState === member.socket.OPEN) member.socket.send(JSON.stringify(message));
  }

  function fail(member: Member, e: ErrorCode): void {
    send(member, { t: "error", e });
  }

  function leave(member: Member): void {
    const room = member.room;
    if (!room) return;
    room.members.delete(member);
    member.room = null;
    for (const other of room.members) send(other, { t: "peer_left", name: member.name });
    if (room.members.size === 0) rooms.delete(room.code);
  }

  function closeRoom(room: Room): void {
    for (const member of room.members) {
      member.room = null;
      member.socket.close(1000, "room closed");
    }
    rooms.delete(room.code);
  }

  function handle(member: Member, address: string, message: Incoming): void {
    switch (message.t) {
      case "create": {
        if (member.room) return fail(member, "bad_message");
        if (rooms.size >= o.maxRooms || !creates.allow(address)) return fail(member, "too_many");
        let code = newCode();
        while (rooms.has(code)) code = newCode();
        const room: Room = { code, film: message.film ?? null, members: new Set([member]), closesAt: o.now() + o.roomLifetimeMs };
        rooms.set(code, room);
        member.name = message.name;
        member.room = room;
        return send(member, { t: "created", code });
      }
      case "join": {
        if (member.room) return fail(member, "bad_message");
        // Counted before the room is looked up, so guessing codes is as slow as it is meant to be.
        if (!joins.allow(address)) return fail(member, "too_many");
        const room = rooms.get(message.code);
        if (!room) return fail(member, "no_room");
        if (room.members.size >= o.maxMembers) return fail(member, "full");
        const names = [...room.members].map((m) => m.name);
        member.name = message.name;
        member.room = room;
        room.members.add(member);
        send(member, room.film ? { t: "joined", film: room.film, names } : { t: "joined", names });
        for (const other of room.members) if (other !== member) send(other, { t: "peer_joined", name: member.name });
        return;
      }
      case "leave":
        return leave(member);
      default: {
        const room = member.room;
        if (!room) return fail(member, "not_in_room");
        // The film chosen together is the room's from now on: whoever joins later gets it.
        if (message.t === "choose") room.film = message.film;
        for (const other of room.members) if (other !== member) send(other, { t: "relay", from: member.name, m: message });
      }
    }
  }

  wss.on("connection", (socket, request) => {
    const address = addressOf(request);
    const member: Member = { socket, name: "", alive: true, room: null, sent: [] };
    members.set(socket, member);
    socket.on("pong", () => {
      member.alive = true;
    });
    socket.on("message", (data, isBinary) => {
      member.alive = true;
      const now = o.now();
      member.sent = member.sent.filter((at) => now - at < 1000);
      member.sent.push(now);
      if (member.sent.length > o.messagesPerSecond) {
        socket.close(1008, "too many messages");
        return;
      }
      const message = isBinary ? null : parse(data.toString());
      if (!message) return fail(member, "bad_message");
      handle(member, address, message);
    });
    socket.on("close", () => {
      leave(member);
      members.delete(socket);
    });
    socket.on("error", () => leave(member));
  });

  const timer = setInterval(() => {
    for (const [socket, member] of members) {
      if (!member.alive) {
        socket.terminate();
        continue;
      }
      member.alive = false;
      socket.ping();
    }
    const now = o.now();
    for (const room of [...rooms.values()]) if (now >= room.closesAt) closeRoom(room);
    creates.sweep();
    joins.sweep();
  }, o.pingEveryMs);
  timer.unref();

  return {
    http,
    roomCount: () => rooms.size,
    close: () =>
      new Promise<void>((resolve) => {
        clearInterval(timer);
        for (const socket of wss.clients) socket.terminate();
        wss.close(() => http.close(() => resolve()));
      }),
  };
}
