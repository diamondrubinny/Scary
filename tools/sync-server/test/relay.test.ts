// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

import assert from "node:assert/strict";
import { after, before, describe, it } from "node:test";
import type { AddressInfo } from "node:net";
import WebSocket from "ws";
import { CODE_ALPHABET, CODE_LENGTH, newCode, normalizeCode, parse } from "../src/protocol.js";
import { createRelay, type Relay } from "../src/server.js";

describe("protocol", () => {
  it("makes codes a remote can type", () => {
    for (let i = 0; i < 200; i++) {
      const code = newCode();
      assert.equal(code.length, CODE_LENGTH);
      assert.ok([...code].every((c) => CODE_ALPHABET.includes(c)), code);
    }
    assert.equal(normalizeCode(" abcd-efgh "), "ABCDEFGH");
    assert.equal(normalizeCode("ABCD0FGH"), null, "0 is not in the alphabet");
    assert.equal(normalizeCode(42), null);
  });

  it("takes only messages that keep every rule, and drops unknown fields", () => {
    assert.deepEqual(parse('{"t":"play","at":1000,"extra":"x"}'), { t: "play", at: 1000 });
    assert.deepEqual(parse('{"t":"position","at":5,"playing":true}'), { t: "position", at: 5, playing: true });
    assert.deepEqual(
      parse('{"t":"create","name":"Dani","film":{"imdb":"tt0081505","title":"The Shining","hash":"AABBCCDDEEFF00112233445566778899AABBCCDD"}}'),
      { t: "create", name: "Dani", film: { imdb: "tt0081505", title: "The Shining", hash: "aabbccddeeff00112233445566778899aabbccdd" } },
    );
    for (const bad of [
      "not json",
      "[]",
      '{"t":"play","at":-1}',
      '{"t":"play","at":1.5}',
      '{"t":"seek","to":99999999999}',
      '{"t":"position","at":5}',
      '{"t":"create","name":"","film":{"imdb":"tt0081505"}}',
      '{"t":"create","name":"Dani","film":{"imdb":"0081505"}}',
      '{"t":"create","name":"Dani","film":{"imdb":"tt0081505","hash":"xyz"}}',
      '{"t":"join","code":"short","name":"Dani"}',
      '{"t":"likes","ids":["nope"]}',
      JSON.stringify({ t: "candidates", ids: Array.from({ length: 31 }, (_, i) => `tt${1000000 + i}`) }),
      '{"t":"choose","film":{"imdb":"x"}}',
      '{"t":"delete_everything"}',
      JSON.stringify({ t: "join", code: "ABCDEFGH", name: "x".repeat(2000) }),
    ]) {
      assert.equal(parse(bad), null, bad);
    }
    assert.deepEqual(parse('{"t":"create","name":"Dani"}'), { t: "create", name: "Dani" });
    // Direction overrides and control characters never reach the other TV's screen.
    assert.deepEqual(parse('{"t":"join","code":"ABCDEFGH","name":"Da\\u202eni\\u0007"}'), { t: "join", code: "ABCDEFGH", name: "Dani" });
  });
});

describe("relay", () => {
  let relay: Relay;
  let url = "";

  before(async () => {
    relay = createRelay({ trustProxy: false, joinsPerMinute: 4, pingEveryMs: 60_000 });
    await new Promise<void>((resolve) => relay.http.listen(0, "127.0.0.1", resolve));
    url = `ws://127.0.0.1:${(relay.http.address() as AddressInfo).port}/sync`;
  });

  after(async () => {
    await relay.close();
  });

  /** A TV: its connection and the messages it received, in order. */
  async function tv(): Promise<{ ws: WebSocket; next: () => Promise<any>; send: (m: unknown) => void }> {
    const ws = new WebSocket(url);
    const inbox: any[] = [];
    const waiting: ((m: any) => void)[] = [];
    ws.on("message", (data) => {
      const message = JSON.parse(data.toString());
      const take = waiting.shift();
      if (take) take(message);
      else inbox.push(message);
    });
    await new Promise((resolve, reject) => {
      ws.once("open", resolve);
      ws.once("error", reject);
    });
    return {
      ws,
      send: (m) => ws.send(typeof m === "string" ? m : JSON.stringify(m)),
      next: () =>
        inbox.length > 0
          ? Promise.resolve(inbox.shift())
          : new Promise((resolve, reject) => {
              const timer = setTimeout(() => reject(new Error("no message")), 2000);
              waiting.push((m) => {
                clearTimeout(timer);
                resolve(m);
              });
            }),
    };
  }

  it("pairs two TVs by a code and passes pause, play and jumps both ways", async () => {
    const host = await tv();
    host.send({ t: "create", name: "Dani", film: { imdb: "tt0081505", title: "The Shining" } });
    const created = await host.next();
    assert.equal(created.t, "created");

    const friend = await tv();
    friend.send({ t: "join", code: created.code.toLowerCase(), name: "Avi" });
    assert.deepEqual(await friend.next(), { t: "joined", film: { imdb: "tt0081505", title: "The Shining" }, names: ["Dani"] });
    assert.deepEqual(await host.next(), { t: "peer_joined", name: "Avi" });

    host.send({ t: "pause", at: 61_000 });
    assert.deepEqual(await friend.next(), { t: "relay", from: "Dani", m: { t: "pause", at: 61_000 } });
    friend.send({ t: "seek", to: 3_730_000 });
    assert.deepEqual(await host.next(), { t: "relay", from: "Avi", m: { t: "seek", to: 3_730_000 } });

    // A third TV is turned away: the room is for two.
    const third = await tv();
    third.send({ t: "join", code: created.code, name: "Moshe" });
    assert.deepEqual(await third.next(), { t: "error", e: "full" });

    friend.ws.close();
    assert.deepEqual(await host.next(), { t: "peer_left", name: "Avi" });
    host.ws.close();
    third.ws.close();
  });

  it("lets two TVs choose the film together, and keeps the one they chose", async () => {
    const host = await tv();
    host.send({ t: "create", name: "Dani" });
    const created = await host.next();
    const friend = await tv();
    friend.send({ t: "join", code: created.code, name: "Avi" });
    assert.deepEqual(await friend.next(), { t: "joined", names: ["Dani"] });
    await host.next();

    host.send({ t: "candidates", ids: ["tt0081505", "tt0070047"] });
    assert.deepEqual(await friend.next(), { t: "relay", from: "Dani", m: { t: "candidates", ids: ["tt0081505", "tt0070047"] } });
    friend.send({ t: "likes", ids: ["tt0070047"] });
    assert.deepEqual(await host.next(), { t: "relay", from: "Avi", m: { t: "likes", ids: ["tt0070047"] } });
    host.send({ t: "choose", film: { imdb: "tt0070047", title: "The Exorcist" } });
    assert.deepEqual(await friend.next(), { t: "relay", from: "Dani", m: { t: "choose", film: { imdb: "tt0070047", title: "The Exorcist" } } });

    // A list that breaks a rule goes nowhere.
    host.send({ t: "likes", ids: ["tt0070047", "tt0070047"] });
    assert.deepEqual(await host.next(), { t: "error", e: "bad_message" });
    host.ws.close();
    friend.ws.close();
  });

  it("refuses bad messages, play before joining, and guessing codes too fast", async () => {
    const someone = await tv();
    someone.send("{nonsense");
    assert.deepEqual(await someone.next(), { t: "error", e: "bad_message" });
    someone.send({ t: "play", at: 0 });
    assert.deepEqual(await someone.next(), { t: "error", e: "not_in_room" });
    const answers: string[] = [];
    for (let i = 0; i < 6; i++) {
      someone.send({ t: "join", code: "ZZZZZZZZ", name: "Guess" });
      answers.push((await someone.next()).e);
    }
    // One attempt was spent above by the first test's friend and third TV; the limit is four a minute per address.
    assert.ok(answers.includes("no_room"));
    assert.equal(answers.at(-1), "too_many");
    someone.ws.close();
  });

  it("closes a room when its last TV leaves", async () => {
    const before = relay.roomCount();
    const host = await tv();
    host.send({ t: "create", name: "Dani", film: { imdb: "tt0081505" } });
    await host.next();
    assert.equal(relay.roomCount(), before + 1);
    host.send({ t: "leave" });
    await new Promise((r) => setTimeout(r, 100));
    assert.equal(relay.roomCount(), before);
    host.ws.close();
  });
});
