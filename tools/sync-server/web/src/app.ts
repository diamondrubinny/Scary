// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

/**
 * Brother night for a friend without SCARY (docs/BROTHER_NIGHT_PLAN.md, section 12): on a phone, a tablet or a
 * computer, join the room by its code, play the film from the friend's own Real-Debrid or TorBox account, and stay in
 * step with the host's TV (AirPlay takes it to an Apple TV). The same protocol as the TVs (src/protocol.ts); the
 * account is reached through this server (src/proxy.ts), the video straight from the service.
 */

type Service = "rd" | "tb";

interface Film {
  imdb: string;
  title?: string;
  hash?: string;
}

/** A video in the friend's account: what to show, and how to get its address. */
interface Video {
  name: string;
  size: number;
  open: () => Promise<string>;
}

const CODE_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
const IMDB = /^tt\d{7,9}$/;
const HASH = /^[0-9a-f]{40}$/;
const MAX_DRIFT_S = 2;
const POSITION_EVERY_MS = 5_000;
const VIDEO = /\.(mkv|mp4|m4v|avi|mov|webm|ts|m2ts|wmv)$/i;
const SAMPLE = /(^|[^a-z])(sample|trailer)([^a-z]|$)/i;
const CINEMETA = "https://v3-cinemeta.strem.io";

// Words ---------------------------------------------------------------------------------------------------------------

const WORDS = {
  he: {
    skip: "לתוכן", title: "ערב אחים", joinTitle: "הצטרפות עם קוד",
    joinWhat: "את הקוד בן 8 התווים רואים על המסך של מי שפתח את הערב. כל אחד צופה מהחשבון שלו, ורק נגינה, עצירה והמקום בסרט עוברים ביניכם.",
    code: "קוד", codeHint: "8 אותיות וספרות, למשל ABCD EFGH", name: "השם שלך", joinButton: "הצטרפות",
    accountTitle: "החשבון שלך",
    accountWhat: "כדי לצפות צריך חשבון Real-Debrid או TorBox משלך. המפתח נשמר רק בדפדפן הזה, ועובר דרך שרת ערב אחים רק כדי לפנות לחשבון שלך. הוא לא נשמר שם ולא נרשם.",
    service: "השירות", token: "מפתח API", tokenHint: "את המפתח מוצאים כאן:", remember: "לזכור בדפדפן הזה", connect: "חיבור",
    chooseTitle: "בוחרים סרט ביחד", chooseHow: "סמנו את הסרטים שאתם רוצים. לא רואים מה השני סימן, רק את הסרטים ששניכם רוצים.",
    matches: "שניכם רוצים", filmNote: "נגנו מהחשבון שלכם. הסרט יתחיל יחד עם מי שפתח את הערב.",
    addSame: "להוסיף את אותו שחרור לחשבון שלי", myFiles: "הקבצים שלי", watchTitle: "צפייה",
    airplay: "כדי לצפות ב־Apple TV: לחצו על סמל AirPlay בנגן. השאירו את הדף פתוח כדי שהסנכרון ימשיך.",
    leave: "יציאה מערב אחים", forget: "שכחת המפתח מהדפדפן",
    privacy: "בלי עוגיות ובלי מעקב. פרטי הסרטים מגיעים מ־Cinemeta, והווידאו מגיע ישר מהחשבון שלכם.",
    badCode: "קוד הוא 8 אותיות וספרות.", needName: "כתבו שם.", connecting: "מתחברים…",
    noRoom: "אין חדר עם הקוד הזה. בדקו אותו עם מי שפתח את הערב.", full: "בחדר הזה כבר יש שני צופים.",
    tooMany: "יותר מדי ניסיונות. חכו דקה ונסו שוב.", unreachable: "אין חיבור לשרת ערב אחים. נסו שוב בעוד רגע.",
    oldRelay: "שרת ערב אחים צריך עדכון.", closed: "ערב אחים נסגר.",
    joined: "הצטרפתם לערב עם %s.", waitingList: "מחכים לרשימת הסרטים של %s…", hostPicks: "%s בוחר באיזה מהם צופים.",
    want: "✓ רוצה", wantLabel: "%s, %s. סימנתם שאתם רוצים", notWanted: "%s, %s",
    noToken: "הדביקו את מפתח ה־API.", badToken: "המפתח לא התקבל. בדקו שהעתקתם את כולו.", checking: "בודקים את החשבון…",
    connected: "החשבון מחובר.", noFiles: "אין בחשבון קובץ וידאו שנראה כמו הסרט הזה. אפשר להוסיף את אותו שחרור, אם יש.",
    loadingFiles: "טוענים את הקבצים שלכם…", adding: "מוסיפים לחשבון שלכם…", preparing: "השירות מכין את הקובץ: %s%",
    addFailed: "השירות לא הוסיף את השחרור (%s).", playFailed: "השירות לא נתן קישור לקובץ (%s). נסו שוב בעוד רגע.",
    ready: "מוכן. מחכים שמי שפתח את הערב ילחץ נגן.", theyPlay: "%s לחץ נגן.", theyPaused: "%s עצר.", theyJumped: "%s קפץ ל־%s.",
    waitingFor: "מחכים ל־%s…", theyReady: "%s מוכן.", came: "%s הצטרף.", left: "%s יצא.", chosen: "%s בחר: %s.",
    forgotten: "המפתח נמחק מהדפדפן.", gb: "GB", mb: "MB",
  },
  en: {
    skip: "Skip to content", title: "Brother night", joinTitle: "Join with a code",
    joinWhat: "The 8-character code is on the screen of whoever opened the evening. Each of you plays from your own account; only play, pause and the place in the film go between you.",
    code: "Code", codeHint: "8 letters and digits, like ABCD EFGH", name: "Your name", joinButton: "Join",
    accountTitle: "Your account",
    accountWhat: "To watch, you need your own Real-Debrid or TorBox account. The key is kept in this browser only, and passes through the Brother night server only to reach your account; it is not kept or logged there.",
    service: "Service", token: "API key", tokenHint: "Find your key here:", remember: "Remember in this browser", connect: "Connect",
    chooseTitle: "Choose a film together", chooseHow: "Mark the films you want. You do not see what the other marked, only the films you both want.",
    matches: "You both want", filmNote: "Play it from your own account; it starts together with whoever opened the evening.",
    addSame: "Add the same release to my account", myFiles: "My files", watchTitle: "Watching",
    airplay: "To watch on an Apple TV, press the AirPlay button in the player. Keep this page open so you stay in step.",
    leave: "Leave Brother night", forget: "Forget the key in this browser",
    privacy: "No cookies, no tracking. Film details come from Cinemeta; the video comes straight from your own account.",
    badCode: "A code is 8 letters and digits.", needName: "Write a name.", connecting: "Connecting…",
    noRoom: "No room has this code. Check it with whoever opened the evening.", full: "This room already has two viewers.",
    tooMany: "Too many tries. Wait a minute and try again.", unreachable: "The Brother night server cannot be reached. Try again in a moment.",
    oldRelay: "The Brother night server needs an update.", closed: "Brother night ended.",
    joined: "You joined %s's evening.", waitingList: "Waiting for %s's list of films…", hostPicks: "%s chooses which one you watch.",
    want: "✓ Want", wantLabel: "%s, %s. You want it", notWanted: "%s, %s",
    noToken: "Paste your API key.", badToken: "The key was not accepted. Check that you copied all of it.", checking: "Checking the account…",
    connected: "Account connected.", noFiles: "No video in your account looks like this film. You can add the same release, when there is one.",
    loadingFiles: "Loading your files…", adding: "Adding to your account…", preparing: "The service is preparing the file: %s%",
    addFailed: "The service did not add the release (%s).", playFailed: "The service gave no link for the file (%s). Try again in a moment.",
    ready: "Ready. Waiting for whoever opened the evening to press Play.", theyPlay: "%s pressed Play.", theyPaused: "%s paused.", theyJumped: "%s jumped to %s.",
    waitingFor: "Waiting for %s…", theyReady: "%s is ready.", came: "%s joined.", left: "%s left.", chosen: "%s chose: %s.",
    forgotten: "The key was removed from this browser.", gb: "GB", mb: "MB",
  },
} as const;

type Key = keyof typeof WORDS.he;
let lang: "he" | "en" = (navigator.language || "").toLowerCase().startsWith("he") ? "he" : "en";

function t(key: Key, ...args: string[]): string {
  let i = 0;
  return WORDS[lang][key].replace(/%s/g, () => args[i++] ?? "");
}

function applyLanguage(): void {
  document.documentElement.lang = lang;
  document.documentElement.dir = lang === "he" ? "rtl" : "ltr";
  document.title = `${t("title")} · SCARY`;
  document.querySelectorAll<HTMLElement>("[data-t]").forEach((el) => {
    el.textContent = t(el.dataset.t as Key);
  });
  const toggle = $("lang");
  toggle.textContent = lang === "he" ? "English" : "עברית";
  toggle.setAttribute("aria-label", lang === "he" ? "English" : "עברית");
  toggle.setAttribute("lang", lang === "he" ? "en" : "he");
  renderCandidates();
}

// Little helpers ------------------------------------------------------------------------------------------------------

function $<T extends HTMLElement = HTMLElement>(id: string): T {
  return document.getElementById(id) as T;
}

function say(text: string, error = false): void {
  const status = $("status");
  status.textContent = text;
  status.classList.toggle("error", error);
}

function show(section: "join" | "account" | "choose" | "film" | "watch"): void {
  for (const id of ["join", "account", "choose", "film", "watch"]) $(id).hidden = id !== section;
  $("leave").hidden = section === "join";
  const heading = $(section).querySelector<HTMLElement>("h2");
  heading?.setAttribute("tabindex", "-1");
  heading?.focus();
}

function clock(seconds: number): string {
  const s = Math.max(0, Math.floor(seconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const r = String(s % 60).padStart(2, "0");
  return h > 0 ? `${h}:${String(m).padStart(2, "0")}:${r}` : `${m}:${r}`;
}

function size(bytes: number): string {
  return bytes >= 1e9 ? `${(bytes / 1e9).toFixed(1)} ${t("gb")}` : `${Math.round(bytes / 1e6)} ${t("mb")}`;
}

/** One line of plain text, as the relay allows names. */
function clean(text: string, max: number): string {
  return Array.from(text)
    .filter((c) => !/[\p{Cc}\p{Cf}]/u.test(c))
    .join("")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, max);
}

function store(): Storage | null {
  try {
    return localStorage;
  } catch {
    return null;
  }
}

// The friend's account ------------------------------------------------------------------------------------------------

let account: { service: Service; token: string } | null = null;

function loadAccount(): void {
  for (const where of [() => sessionStorage, () => localStorage]) {
    try {
      const raw = where().getItem("scary-together-account");
      const parsed = raw ? (JSON.parse(raw) as { service?: string; token?: string }) : null;
      if (parsed && (parsed.service === "rd" || parsed.service === "tb") && typeof parsed.token === "string") {
        account = { service: parsed.service, token: parsed.token };
        return;
      }
    } catch {
      // Private browsing or blocked storage: the key is asked for again.
    }
  }
}

function saveAccount(remember: boolean): void {
  const value = JSON.stringify(account);
  try {
    (remember ? localStorage : sessionStorage).setItem("scary-together-account", value);
  } catch {
    // Kept for this page only.
  }
}

function forgetAccount(): void {
  account = null;
  for (const where of [() => sessionStorage, () => localStorage]) {
    try {
      where().removeItem("scary-together-account");
    } catch {
      // Nothing was kept there.
    }
  }
  $("forget").hidden = true;
  say(t("forgotten"));
}

class ServiceError extends Error {
  constructor(readonly status: number, readonly name: string) {
    super(name);
  }
}

/** One request to the friend's own account, through this server (src/proxy.ts). */
async function api(action: string, params: Record<string, unknown> = {}): Promise<any> {
  if (!account) throw new ServiceError(401, "NO_TOKEN");
  const response = await fetch(`/api/${account.service}/${action}`, {
    method: "POST",
    headers: { "X-Scary": "1", Authorization: `Bearer ${account.token}`, "Content-Type": "application/json" },
    body: JSON.stringify(params),
    credentials: "omit",
    cache: "no-store",
  });
  const text = await response.text();
  let body: any = null;
  try {
    body = text ? JSON.parse(text) : null;
  } catch {
    body = null;
  }
  if (!response.ok || (account.service === "tb" && body && body.success === false)) {
    const name = typeof body?.error === "string" ? body.error : typeof body?.error_code === "number" ? `ERROR ${body.error_code}` : `HTTP ${response.status}`;
    throw new ServiceError(response.status, String(name).slice(0, 48));
  }
  return account.service === "tb" ? body?.data : body;
}

function https(value: unknown): string | null {
  if (typeof value !== "string" || !value.startsWith("https://") || value.length > 4096) return null;
  try {
    return new URL(value).protocol === "https:" ? value : null;
  } catch {
    return null;
  }
}

const canHls = (): boolean => document.createElement("video").canPlayType("application/vnd.apple.mpegurl") !== "";

/** Real-Debrid: a finished torrent's biggest video, unrestricted; HLS where the browser plays it (Safari). */
async function rdOpen(link: string): Promise<string> {
  const unrestricted = await api("unrestrict", { link });
  const direct = https(unrestricted?.download);
  if (canHls() && typeof unrestricted?.id === "string") {
    try {
      const streams = await api("transcode", { id: unrestricted.id });
      const apple = streams?.apple && typeof streams.apple === "object" ? Object.values(streams.apple) : [];
      const hls = apple.map(https).find((u) => u !== null);
      if (hls) return hls;
    } catch {
      // No stream for it: the file itself.
    }
  }
  if (!direct) throw new ServiceError(502, "NO_LINK");
  return direct;
}

function rdVideos(info: any): Video[] {
  const links: string[] = Array.isArray(info?.links) ? info.links : [];
  const selected = (Array.isArray(info?.files) ? info.files : []).filter((f: any) => f?.selected === 1);
  return selected
    .map((f: any, i: number) => ({ name: String(f.path ?? "").replace(/^\//, ""), size: Number(f.bytes) || 0, link: links[i] }))
    .filter((f: any) => typeof f.link === "string" && VIDEO.test(f.name) && !SAMPLE.test(f.name))
    .map((f: any) => ({ name: f.name, size: f.size, open: () => rdOpen(f.link) }));
}

function tbVideos(torrent: any): Video[] {
  const id = Number(torrent?.id);
  return (Array.isArray(torrent?.files) ? torrent.files : [])
    .filter((f: any) => VIDEO.test(String(f?.name ?? "")) && !SAMPLE.test(String(f?.short_name ?? f?.name ?? "")))
    .map((f: any) => ({
      name: String(f.short_name ?? f.name),
      size: Number(f.size) || 0,
      open: async () => {
        const url = https(await api("link", { torrent: id, file: Number(f.id) }));
        if (!url) throw new ServiceError(502, "NO_LINK");
        return url;
      },
    }));
}

/** Every finished video in the account. */
async function allVideos(): Promise<Video[]> {
  if (!account) return [];
  if (account.service === "tb") {
    const list = await api("torrents");
    return (Array.isArray(list) ? list : []).filter((x: any) => x?.download_present || x?.download_finished).flatMap(tbVideos);
  }
  const list = await api("torrents");
  const done = (Array.isArray(list) ? list : []).filter((x: any) => x?.status === "downloaded").slice(0, 30);
  const out: Video[] = [];
  for (const torrent of done) {
    try {
      out.push(...rdVideos(await api("info", { id: torrent.id })));
    } catch {
      // One torrent that cannot be read does not hide the others.
    }
  }
  return out;
}

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/** Adds the host's release ([hash]) to the friend's own account, at their press, and waits for it to be ready. */
async function addSame(hash: string): Promise<Video[]> {
  if (!account) return [];
  if (account.service === "tb") {
    const created = await api("add", { hash });
    const id = Number(created?.torrent_id ?? created?.id);
    for (let i = 0; i < 90; i++) {
      const torrent = await api("torrent", { id });
      if (torrent?.download_present || torrent?.download_finished) return tbVideos(torrent);
      say(t("preparing", String(Math.round((Number(torrent?.progress) || 0) * 100))));
      await sleep(4000);
    }
    return [];
  }
  const added = await api("add", { hash });
  const id = String(added?.id ?? "");
  for (let i = 0; i < 90; i++) {
    const info = await api("info", { id });
    if (info?.status === "waiting_files_selection") {
      const files = (Array.isArray(info.files) ? info.files : []).filter((f: any) => VIDEO.test(String(f?.path ?? ""))).map((f: any) => f.id);
      await api("select", { id, files: files.length > 0 ? files.join(",") : "all" });
    } else if (info?.status === "downloaded") {
      return rdVideos(info);
    } else if (["error", "magnet_error", "virus", "dead"].includes(info?.status)) {
      throw new ServiceError(422, String(info.status).toUpperCase());
    } else {
      say(t("preparing", String(Number(info?.progress) || 0)));
    }
    await sleep(4000);
  }
  return [];
}

// The room ------------------------------------------------------------------------------------------------------------

let socket: WebSocket | null = null;
let myName = "";
let host = "";
let film: Film | null = null;
let choosing = false;
let candidates: string[] = [];
let mine = new Set<string>();
let theirs = new Set<string>();
const meta = new Map<string, { name: string; year: string; poster: string | null }>();

function send(message: unknown): void {
  if (socket?.readyState === WebSocket.OPEN) socket.send(JSON.stringify(message));
}

function connect(code: string, name: string): void {
  socket?.close();
  myName = name;
  say(t("connecting"));
  const ws = new WebSocket(`${location.protocol === "https:" ? "wss" : "ws"}://${location.host}/sync`);
  socket = ws;
  ws.onopen = () => ws.send(JSON.stringify({ t: "join", code, name }));
  ws.onmessage = (event) => {
    if (ws !== socket || typeof event.data !== "string" || event.data.length > 4096) return;
    let m: any;
    try {
      m = JSON.parse(event.data);
    } catch {
      return;
    }
    onMessage(m);
  };
  ws.onclose = () => {
    if (ws !== socket) return;
    socket = null;
    if (!$("join").hidden) return;
    say(t("closed"), true);
  };
  ws.onerror = () => {
    if (ws === socket && $("join").hidden === false) say(t("unreachable"), true);
  };
}

function filmOf(value: any): Film | null {
  if (!value || typeof value.imdb !== "string" || !IMDB.test(value.imdb)) return null;
  const out: Film = { imdb: value.imdb };
  if (typeof value.title === "string") out.title = clean(value.title, 120);
  if (typeof value.hash === "string" && HASH.test(value.hash.toLowerCase())) out.hash = value.hash.toLowerCase();
  return out;
}

function idsOf(value: any): string[] {
  return Array.isArray(value) ? value.filter((id) => typeof id === "string" && IMDB.test(id)).slice(0, 30) : [];
}

function onMessage(m: any): void {
  switch (m?.t) {
    case "joined": {
      host = Array.isArray(m.names) && typeof m.names[0] === "string" ? clean(m.names[0], 24) : "";
      film = filmOf(m.film);
      choosing = film === null;
      say(t("joined", host));
      afterJoin();
      return;
    }
    case "peer_joined":
      return say(t("came", clean(String(m.name ?? ""), 24)));
    case "peer_left":
      return say(t("left", clean(String(m.name ?? ""), 24)));
    case "error": {
      const words: Record<string, Key> = { no_room: "noRoom", full: "full", too_many: "tooMany", bad_message: "oldRelay" };
      const key = words[m.e];
      if (key && !$("join").hidden) {
        say(t(key), true);
        socket?.close();
        socket = null;
      }
      return;
    }
    case "relay":
      return onRelayed(clean(String(m.from ?? ""), 24), m.m);
  }
}

function onRelayed(from: string, m: any): void {
  switch (m?.t) {
    case "candidates":
      candidates = idsOf(m.ids);
      mine = new Set();
      theirs = new Set();
      choosing = true;
      say("");
      if (account) show("choose");
      void loadMeta();
      renderCandidates();
      return;
    case "likes":
      theirs = new Set(idsOf(m.ids).filter((id) => candidates.includes(id)));
      renderCandidates();
      return;
    case "choose": {
      const chosen = filmOf(m.film);
      if (!chosen) return;
      film = chosen;
      choosing = false;
      say(t("chosen", from, chosen.title ?? meta.get(chosen.imdb)?.name ?? chosen.imdb));
      void openFilm();
      return;
    }
  }
  onSync(from, m);
}

function afterJoin(): void {
  if (!account) {
    show("account");
    return;
  }
  $("forget").hidden = false;
  if (film) void openFilm();
  else {
    show("choose");
    if (candidates.length === 0) say(t("waitingList", host));
  }
}

// Choosing together ---------------------------------------------------------------------------------------------------

async function loadMeta(): Promise<void> {
  await Promise.all(
    candidates.filter((id) => !meta.has(id)).map(async (id) => {
      try {
        const response = await fetch(`${CINEMETA}/meta/movie/${id}.json`, { credentials: "omit", referrerPolicy: "no-referrer" });
        const body: any = await response.json();
        const m = body?.meta;
        meta.set(id, {
          name: typeof m?.name === "string" ? clean(m.name, 120) : id,
          year: typeof m?.year === "string" || typeof m?.year === "number" ? String(m.year).slice(0, 9) : "",
          poster: https(m?.poster),
        });
      } catch {
        meta.set(id, { name: id, year: "", poster: null });
      }
    }),
  );
  renderCandidates();
}

function renderCandidates(): void {
  const list = $("candidates");
  if (!list) return;
  const focused = (document.activeElement as HTMLElement | null)?.dataset?.id;
  list.replaceChildren(
    ...candidates.map((id) => {
      const info = meta.get(id) ?? { name: id, year: "", poster: null };
      const wanted = mine.has(id);
      const item = document.createElement("li");
      const button = document.createElement("button");
      button.type = "button";
      button.dataset.id = id;
      button.setAttribute("aria-pressed", String(wanted));
      button.setAttribute("aria-label", wanted ? t("wantLabel", info.name, info.year) : t("notWanted", info.name, info.year));
      if (info.poster) {
        const img = document.createElement("img");
        img.src = info.poster;
        img.alt = "";
        img.loading = "lazy";
        img.referrerPolicy = "no-referrer";
        button.append(img);
      }
      const text = document.createElement("span");
      text.className = "meta";
      text.textContent = info.year ? `${info.name} (${info.year})` : info.name;
      if (wanted) {
        const mark = document.createElement("span");
        mark.className = "mark";
        mark.textContent = t("want");
        text.append(mark);
      }
      button.append(text);
      button.addEventListener("click", () => {
        if (mine.has(id)) mine.delete(id);
        else mine.add(id);
        send({ t: "likes", ids: candidates.filter((c) => mine.has(c)) });
        renderCandidates();
      });
      item.append(button);
      return item;
    }),
  );
  if (focused) list.querySelector<HTMLElement>(`[data-id="${focused}"]`)?.focus();
  const both = candidates.filter((id) => mine.has(id) && theirs.has(id));
  $("matches").hidden = both.length === 0;
  $("matches-list").textContent = both.map((id) => meta.get(id)?.name ?? id).join(" · ");
  $("host-picks").textContent = t("hostPicks", host);
}

// The film ------------------------------------------------------------------------------------------------------------

function titleWords(title: string): string[] {
  return title
    .toLowerCase()
    .normalize("NFKD")
    .replace(/[^a-z0-9֐-׿]+/g, " ")
    .split(" ")
    .filter((w) => w.length > 1 && !["the", "a", "an", "of"].includes(w));
}

async function openFilm(): Promise<void> {
  if (!film) return;
  show("film");
  const title = film.title ?? meta.get(film.imdb)?.name ?? film.imdb;
  $("film-h").textContent = title;
  const addButton = $<HTMLButtonElement>("add-same");
  addButton.hidden = !film.hash;
  const files = $("files");
  files.replaceChildren();
  say(t("loadingFiles"));
  try {
    const words = titleWords(title);
    const videos = (await allVideos())
      .map((v) => ({ v, score: words.filter((w) => v.name.toLowerCase().replace(/[._-]+/g, " ").includes(w)).length }))
      .filter((x) => words.length === 0 || x.score >= Math.max(1, Math.ceil(words.length * 0.7)))
      .sort((a, b) => b.score - a.score || b.v.size - a.v.size)
      .map((x) => x.v);
    renderFiles(videos);
    say(videos.length > 0 ? "" : t("noFiles"));
  } catch (e) {
    handleServiceError(e);
  }
}

function renderFiles(videos: Video[]): void {
  $("files").replaceChildren(
    ...videos.slice(0, 40).map((video) => {
      const item = document.createElement("li");
      const button = document.createElement("button");
      button.type = "button";
      button.textContent = `${video.name} · ${size(video.size)}`;
      button.dir = "auto";
      button.addEventListener("click", () => void play(video, button));
      item.append(button);
      return item;
    }),
  );
}

function handleServiceError(e: unknown): void {
  const name = e instanceof ServiceError ? e.name : "UNREACHABLE";
  if (e instanceof ServiceError && (e.status === 401 || name === "BAD_TOKEN" || name === "bad_token")) {
    forgetAccount();
    show("account");
    say(t("badToken"), true);
    return;
  }
  say(t("playFailed", name), true);
}

async function play(video: Video, button?: HTMLButtonElement): Promise<void> {
  if (button) button.disabled = true;
  try {
    const url = await video.open();
    startWatching(url);
  } catch (e) {
    handleServiceError(e);
  } finally {
    if (button) button.disabled = false;
  }
}

// Watching in step ----------------------------------------------------------------------------------------------------

let applying = false;
let wasBuffering = false;
let positionTimer: number | undefined;
let wakeLock: { release: () => Promise<void> } | null = null;

function apply(action: () => void): void {
  applying = true;
  action();
  // The media events of what was applied arrive after this returns: they are let go by in a moment.
  setTimeout(() => (applying = false), 400);
}

function startWatching(url: string): void {
  const video = $<HTMLVideoElement>("video");
  show("watch");
  video.src = url;
  // A friend who comes in waits, paused, for the host; the host hears that they are ready.
  apply(() => video.pause());
  send({ t: "ready" });
  say(t("ready"));
  window.clearInterval(positionTimer);
  positionTimer = window.setInterval(() => {
    send({ t: "position", at: Math.round(video.currentTime * 1000), playing: !video.paused });
  }, POSITION_EVERY_MS);
  const nav = navigator as Navigator & { wakeLock?: { request: (type: "screen") => Promise<{ release: () => Promise<void> }> } };
  nav.wakeLock?.request("screen").then((lock) => (wakeLock = lock)).catch(() => undefined);
}

function wireVideo(): void {
  const video = $<HTMLVideoElement>("video");
  const at = () => Math.max(0, Math.round(video.currentTime * 1000));
  video.addEventListener("play", () => {
    if (!applying) send({ t: "play", at: at() });
  });
  video.addEventListener("pause", () => {
    if (!applying) send({ t: "pause", at: at() });
  });
  video.addEventListener("seeked", () => {
    if (!applying) send({ t: "seek", to: at() });
  });
  video.addEventListener("waiting", () => {
    if (!video.paused) {
      wasBuffering = true;
      send({ t: "buffering" });
    }
  });
  video.addEventListener("playing", () => {
    if (wasBuffering) {
      wasBuffering = false;
      send({ t: "play", at: at() });
    }
  });
}

function onSync(from: string, m: any): void {
  const video = $<HTMLVideoElement>("video");
  const watching = !$("watch").hidden;
  const ms = (value: unknown): number | null => (typeof value === "number" && Number.isInteger(value) && value >= 0 ? value : null);
  switch (m?.t) {
    case "play": {
      const atMs = ms(m.at);
      say(t("theyPlay", from));
      if (!watching || atMs === null) return;
      apply(() => {
        if (Math.abs(video.currentTime - atMs / 1000) > MAX_DRIFT_S) video.currentTime = atMs / 1000;
        void video.play().catch(() => undefined);
      });
      return;
    }
    case "pause": {
      const atMs = ms(m.at);
      say(t("theyPaused", from));
      if (!watching || atMs === null) return;
      apply(() => {
        video.pause();
        if (Math.abs(video.currentTime - atMs / 1000) > MAX_DRIFT_S) video.currentTime = atMs / 1000;
      });
      return;
    }
    case "seek": {
      const toMs = ms(m.to);
      if (toMs === null) return;
      say(t("theyJumped", from, clock(toMs / 1000)));
      if (watching) apply(() => (video.currentTime = toMs / 1000));
      return;
    }
    case "position": {
      const atMs = ms(m.at);
      // Only the place, quietly, and only when both are playing or both paused (as the TVs do).
      if (!watching || atMs === null || typeof m.playing !== "boolean" || m.playing === video.paused) return;
      if (Math.abs(video.currentTime - atMs / 1000) > MAX_DRIFT_S) apply(() => (video.currentTime = atMs / 1000));
      return;
    }
    case "buffering":
      say(t("waitingFor", from));
      if (watching) apply(() => video.pause());
      return;
    case "ready":
      return say(t("theyReady", from));
    case "leave":
      return say(t("left", from));
  }
}

function leave(): void {
  send({ t: "leave" });
  socket?.close();
  socket = null;
  const video = $<HTMLVideoElement>("video");
  video.pause();
  video.removeAttribute("src");
  video.load();
  window.clearInterval(positionTimer);
  void wakeLock?.release().catch(() => undefined);
  wakeLock = null;
  film = null;
  candidates = [];
  show("join");
  say("");
}

// Start ---------------------------------------------------------------------------------------------------------------

function normalizeCode(text: string): string | null {
  const code = text.replace(/[\s-]/g, "").toUpperCase();
  return code.length === 8 && [...code].every((c) => CODE_ALPHABET.includes(c)) ? code : null;
}

function start(): void {
  loadAccount();
  applyLanguage();
  wireVideo();
  // The code can come in the address's fragment (the TV's QR code): it never reaches any server that way.
  const fromLink = normalizeCode(decodeURIComponent(location.hash.slice(1)));
  if (fromLink) {
    $<HTMLInputElement>("code").value = `${fromLink.slice(0, 4)} ${fromLink.slice(4)}`;
    history.replaceState(null, "", location.pathname);
  }
  const savedName = store()?.getItem("scary-together-name");
  if (savedName) $<HTMLInputElement>("name").value = savedName;
  $("forget").hidden = account === null;

  $("lang").addEventListener("click", () => {
    lang = lang === "he" ? "en" : "he";
    applyLanguage();
  });

  $("join-form").addEventListener("submit", (event) => {
    event.preventDefault();
    const code = normalizeCode($<HTMLInputElement>("code").value);
    const name = clean($<HTMLInputElement>("name").value, 24);
    if (!code) return say(t("badCode"), true);
    if (!name) return say(t("needName"), true);
    try {
      store()?.setItem("scary-together-name", name);
    } catch {
      // Asked again next time.
    }
    connect(code, name);
  });

  document.querySelectorAll<HTMLInputElement>('input[name="service"]').forEach((radio) =>
    radio.addEventListener("change", () => {
      const link = $<HTMLAnchorElement>("token-link");
      const tb = radio.value === "tb" && radio.checked;
      if (!radio.checked) return;
      link.href = tb ? "https://torbox.app/settings" : "https://real-debrid.com/apitoken";
      link.textContent = tb ? "torbox.app/settings" : "real-debrid.com/apitoken";
    }),
  );

  $("account-form").addEventListener("submit", async (event) => {
    event.preventDefault();
    const token = $<HTMLInputElement>("token").value.trim();
    const service = (document.querySelector<HTMLInputElement>('input[name="service"]:checked')?.value ?? "rd") as Service;
    if (!/^[A-Za-z0-9_\-.]{16,256}$/.test(token)) return say(t("noToken"), true);
    account = { service, token };
    say(t("checking"));
    try {
      await api("user");
      saveAccount($<HTMLInputElement>("remember").checked);
      $<HTMLInputElement>("token").value = "";
      say(t("connected"));
      afterJoin();
    } catch (e) {
      account = null;
      say(e instanceof ServiceError && e.status !== 401 && e.status !== 403 ? t("playFailed", e.name) : t("badToken"), true);
    }
  });

  $("add-same").addEventListener("click", async () => {
    const hash = film?.hash;
    if (!hash) return;
    const button = $<HTMLButtonElement>("add-same");
    button.disabled = true;
    say(t("adding"));
    try {
      const videos = (await addSame(hash)).sort((a, b) => b.size - a.size);
      const first = videos[0];
      if (first) await play(first);
      else say(t("noFiles"), true);
    } catch (e) {
      if (e instanceof ServiceError && e.status === 401) handleServiceError(e);
      else say(t("addFailed", e instanceof ServiceError ? e.name : "UNREACHABLE"), true);
    } finally {
      button.disabled = false;
    }
  });

  $("leave").addEventListener("click", leave);
  $("forget").addEventListener("click", forgetAccount);
  show("join");
  $<HTMLInputElement>(fromLink ? "name" : "code").focus();
}

start();
