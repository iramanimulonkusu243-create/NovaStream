// Tests du serveur : `npm test` (Node 20 ou plus récent, aucune dépendance).
// YouTube, le cache Cloudflare, D1 et le limiteur de débit sont remplacés par des doublures : rien ne sort sur le réseau.
import { afterEach, beforeEach, describe, test } from "node:test";
import assert from "node:assert/strict";
import worker, { parseYouTubeDuration, quotaDay } from "../src/index.js";

const ORIGIN = "https://api.test";
const API_KEY = "SECRET-KEY-123";
const ENV = { YOUTUBE_API_KEY: API_KEY };

const realFetch = globalThis.fetch;
const realConsoleError = console.error;

let youtubeCalls; // appels « videos » et « search » reçus par la fausse API YouTube : { path, params }
let channelCalls; // appels « channels » (photos de profil des chaînes), comptés à part
let youtubeReply; // ({ path, params }) => Response
let channelsReply; // idem pour « channels » ; par défaut, une photo pour chaque chaîne demandée
let logged; // lignes envoyées à console.error par le serveur

beforeEach(() => {
  youtubeCalls = [];
  channelCalls = [];
  logged = [];
  youtubeReply = () => {
    throw new Error("appel YouTube inattendu");
  };
  channelsReply = ({ params }) => jsonResponse({ items: params.id.split(",").map((channelId) => channel(channelId)) });
  globalThis.fetch = async (input) => {
    const url = new URL(typeof input === "string" ? input : input.url);
    const call = { path: url.pathname.replace("/youtube/v3/", ""), params: Object.fromEntries(url.searchParams) };
    if (call.path === "channels") {
      channelCalls.push(call);
      return channelsReply(call);
    }
    youtubeCalls.push(call);
    return youtubeReply(call);
  };
  console.error = (...args) => logged.push(args.map(String).join(" "));
});

afterEach(() => {
  globalThis.fetch = realFetch;
  console.error = realConsoleError;
  delete globalThis.caches;
});

// ---------- doublures ----------

const id = (n) => `vid${String(n).padStart(8, "0")}`; // 11 caractères, comme un vrai identifiant

function video(
  videoId,
  { duration = "PT1H2M3S", views = "12345", likes = "321", channelId = "UC_channel", categoryId, language, tags, comments } = {}
) {
  return {
    id: videoId,
    snippet: {
      title: `Titre ${videoId}`,
      channelTitle: "Ma chaîne",
      channelId,
      publishedAt: "2026-01-02T03:04:05Z",
      ...(categoryId ? { categoryId } : {}),
      ...(language ? { defaultAudioLanguage: language } : {}),
      ...(tags ? { tags } : {}),
      thumbnails: {
        default: { url: `https://i.ytimg.com/vi/${videoId}/default.jpg` },
        medium: { url: `https://i.ytimg.com/vi/${videoId}/mqdefault.jpg` },
        high: { url: `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg` },
      },
    },
    contentDetails: { duration },
    statistics: {
      viewCount: views,
      ...(likes === null ? {} : { likeCount: likes }),
      ...(comments ? { commentCount: comments } : {}),
    },
  };
}

const avatarUrl = (channelId, size = 240) => `https://yt3.ggpht.com/${channelId}=s${size}-c-k-c0x00ffffff-no-rj`;

function channel(channelId, thumbnails = {
  default: { url: avatarUrl(channelId, 88) },
  medium: { url: avatarUrl(channelId, 240) },
  high: { url: avatarUrl(channelId, 800) },
}, country) {
  return { id: channelId, snippet: { title: `Chaîne ${channelId}`, thumbnails, ...(country ? { country } : {}) } };
}

const jsonResponse = (data, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });

const youtubeError = (status, reason, message = "Erreur simulée") =>
  jsonResponse({ error: { code: status, message, errors: [{ reason }] } }, status);

/** Fausse base D1 : comprend uniquement les requêtes SQL du serveur et signale toute autre. */
function fakeDb({ broken = false } = {}) {
  const searchCache = new Map(); // clé -> { body, expiresAt }
  const usage = new Map(); // jour -> nombre de recherches
  const unexpected = [];

  function execute(sql, args) {
    if (broken) throw new Error("D1 indisponible");
    const text = sql.replace(/\s+/g, " ").trim();
    if (text.startsWith("CREATE TABLE IF NOT EXISTS")) return null;
    if (text.startsWith("SELECT body FROM search_cache")) {
      const [key, now] = args;
      const row = searchCache.get(key);
      return row && row.expiresAt > now ? { body: row.body } : null;
    }
    if (text.startsWith("INSERT INTO api_usage")) {
      const [day] = args;
      const searches = (usage.get(day) || 0) + 1;
      usage.set(day, searches);
      return { searches };
    }
    if (text.startsWith("INSERT OR REPLACE INTO search_cache")) {
      const [key, body, expiresAt] = args;
      searchCache.set(key, { body, expiresAt });
      return null;
    }
    if (text.startsWith("DELETE FROM search_cache")) {
      const [now] = args;
      for (const [key, row] of searchCache) if (row.expiresAt <= now) searchCache.delete(key);
      return null;
    }
    if (text.startsWith("DELETE FROM api_usage")) {
      const [cutoff] = args;
      for (const day of [...usage.keys()]) if (day < cutoff) usage.delete(day);
      return null;
    }
    unexpected.push(text);
    throw new Error(`SQL inattendu : ${text}`);
  }

  const prepare = (sql) => {
    let args = [];
    const statement = {
      bind(...values) {
        args = values;
        return statement;
      },
      async first() {
        return execute(sql, args);
      },
      async run() {
        execute(sql, args);
        return { success: true };
      },
    };
    return statement;
  };

  return { prepare, batch: async (statements) => Promise.all(statements.map((s) => s.run())), searchCache, usage, unexpected };
}

function fakeLimiter(allow = true) {
  const keys = [];
  return {
    keys,
    limit: async ({ key }) => {
      keys.push(key);
      return { success: allow };
    },
  };
}

/** Cache Cloudflare simulé (`caches.default`). */
function installFakeEdgeCache() {
  const store = new Map();
  globalThis.caches = {
    default: {
      match: async (request) => store.get(request.url)?.clone(),
      put: async (request, response) => {
        store.set(request.url, response);
      },
    },
  };
  return store;
}

async function call(path, { env = ENV, method = "GET", headers = {} } = {}) {
  const pending = [];
  const ctx = { waitUntil: (promise) => pending.push(promise) };
  const response = await worker.fetch(new Request(ORIGIN + path, { method, headers }), env, ctx);
  await Promise.all(pending);
  return response;
}

// ---------- routes générales ----------

describe("routes générales", () => {
  test("GET / annonce que le service est en ligne", async () => {
    const response = await call("/");
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { service: "NovaStream API", status: "online" });
    assert.equal(response.headers.get("Cache-Control"), "no-store");
    assert.equal(response.headers.get("X-Content-Type-Options"), "nosniff");
  });

  test("les méthodes autres que GET sont refusées", async () => {
    for (const method of ["POST", "PUT", "DELETE"]) {
      const response = await call("/api/youtube/feed", { method });
      assert.equal(response.status, 405, method);
      assert.equal(response.headers.get("Allow"), "GET");
      assert.equal((await response.json()).code, "method_not_allowed");
    }
    assert.equal(youtubeCalls.length, 0);
  });

  test("une adresse inconnue renvoie 404", async () => {
    const response = await call("/nimporte/quoi");
    assert.equal(response.status, 404);
    assert.equal((await response.json()).code, "not_found");
  });

  test("l'ancienne connexion Google répond 410 sur /oauth/*", async () => {
    for (const path of ["/oauth/start", "/oauth/callback?code=abc&state=xyz", "/oauth/status"]) {
      const response = await call(path);
      assert.equal(response.status, 410, path);
      assert.equal((await response.json()).code, "gone");
    }
    assert.equal(youtubeCalls.length, 0);
  });
});

describe("/privacy", () => {
  test("sert la politique en HTML, sans contact tant que CONTACT_EMAIL est vide", async () => {
    const response = await call("/privacy");
    assert.equal(response.status, 200);
    assert.match(response.headers.get("Content-Type"), /^text\/html/);
    const html = await response.text();
    assert.match(html, /Politique de confidentialité/);
    assert.match(html, /Conditions d’utilisation de YouTube/);
    assert.ok(!html.includes("mailto:"));
    assert.ok(!html.includes("{email}"));
  });

  test("affiche l'adresse de contact quand elle est configurée", async () => {
    const html = await (await call("/privacy", { env: { ...ENV, CONTACT_EMAIL: "contact@exemple.org" } })).text();
    assert.ok(html.includes('<a href="mailto:contact@exemple.org">contact@exemple.org</a>'));
    assert.ok(!html.includes("{email}"));
  });

  test("échappe le HTML d'une adresse de contact mal formée", async () => {
    const html = await (await call("/privacy", { env: { ...ENV, CONTACT_EMAIL: '<script>alert("x")</script>' } })).text();
    assert.ok(!html.includes("<script"));
    assert.ok(html.includes("&lt;script&gt;"));
    assert.ok(!html.includes("mailto:"));
  });

  test("ne passe pas par le limiteur de débit ni par YouTube", async () => {
    const limiter = fakeLimiter(false);
    const response = await call("/privacy", { env: { ...ENV, RATE_LIMITER: limiter } });
    assert.equal(response.status, 200);
    assert.equal(limiter.keys.length, 0);
    assert.equal(youtubeCalls.length, 0);
  });
});

// ---------- flux ----------

describe("/api/youtube/feed", () => {
  test("renvoie les vidéos populaires au format de l'application", async () => {
    youtubeReply = () =>
      jsonResponse({ items: [video(id(1)), video(id(2), { duration: "PT45S", views: "7" })], nextPageToken: "NEXT_1" });

    const response = await call("/api/youtube/feed?categoryId=10&regionCode=fr&pageToken=PAGE_1");
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Cache-Control"), "public, max-age=300");

    const body = await response.json();
    assert.equal(body.nextPageToken, "NEXT_1");
    assert.deepEqual(body.items[0], {
      kind: "video",
      id: id(1),
      title: `Titre ${id(1)}`,
      channelTitle: "Ma chaîne",
      channelId: "UC_channel",
      channelThumbnailUrl: avatarUrl("UC_channel"),
      thumbnailUrl: `https://i.ytimg.com/vi/${id(1)}/hqdefault.jpg`,
      viewCount: "12345",
      likeCount: "321",
      durationSeconds: "3723",
      publishedAt: "2026-01-02T03:04:05Z",
      categoryId: "",
      channelCountry: "",
      language: "",
      tags: [],
      commentCount: "",
    });
    assert.equal(body.items[1].durationSeconds, "45");
    assert.equal(body.items[1].viewCount, "7");

    assert.equal(youtubeCalls.length, 1);
    assert.equal(channelCalls.length, 1);
    const [{ path, params }] = youtubeCalls;
    assert.equal(path, "videos");
    assert.equal(params.part, "snippet,contentDetails,statistics");
    assert.equal(params.chart, "mostPopular");
    assert.equal(params.maxResults, "12");
    assert.equal(params.videoCategoryId, "10");
    assert.equal(params.regionCode, "FR");
    assert.equal(params.pageToken, "PAGE_1");
    assert.equal(params.key, API_KEY);
  });

  test("complète les champs manquants et ignore les entrées sans identifiant", async () => {
    youtubeReply = () =>
      jsonResponse({
        items: [{ id: id(1), snippet: { title: "Seul" } }, { snippet: { title: "Sans identifiant" } }],
      });
    const body = await (await call("/api/youtube/feed")).json();
    assert.equal(body.items.length, 1);
    assert.equal(body.items[0].thumbnailUrl, "");
    assert.equal(body.items[0].viewCount, "0");
    assert.equal(body.items[0].likeCount, "");
    assert.equal(body.items[0].channelThumbnailUrl, "");
    assert.equal(body.items[0].durationSeconds, "0");
    assert.equal(body.nextPageToken, null);
    assert.equal(channelCalls.length, 0, "aucune chaîne connue : pas d'appel « channels »");
  });

  test("choisit la meilleure miniature disponible", async () => {
    const withThumbnails = (thumbnails) => ({ ...video(id(1)), snippet: { title: "t", thumbnails } });
    youtubeReply = () =>
      jsonResponse({
        items: [
          withThumbnails({ medium: { url: "https://i/medium.jpg" }, default: { url: "https://i/default.jpg" } }),
          { ...withThumbnails({ default: { url: "https://i/default.jpg" } }), id: id(2) },
        ],
      });
    const body = await (await call("/api/youtube/feed")).json();
    assert.deepEqual(
      body.items.map((item) => item.thumbnailUrl),
      ["https://i/medium.jpg", "https://i/default.jpg"]
    );
  });

  test("la région par défaut est la RDC et un code invalide y revient", async () => {
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    await call("/api/youtube/feed");
    await call("/api/youtube/feed?regionCode=zzz9");
    assert.deepEqual(
      youtubeCalls.map((c) => c.params.regionCode),
      ["CD", "CD"]
    );
  });

  test("se rabat sur les États-Unis quand le pays demandé n'a pas de liste", async () => {
    youtubeReply = ({ params }) => jsonResponse({ items: params.regionCode === "US" ? [video(id(1))] : [] });
    const body = await (await call("/api/youtube/feed?regionCode=CD")).json();
    assert.equal(body.items.length, 1);
    assert.deepEqual(
      youtubeCalls.map((c) => c.params.regionCode),
      ["CD", "US"]
    );
  });

  test("se rabat aussi sur les États-Unis si YouTube refuse la région demandée", async () => {
    youtubeReply = ({ params }) =>
      params.regionCode === "CD" ? youtubeError(400, "invalidRegionCode") : jsonResponse({ items: [video(id(1))] });
    const response = await call("/api/youtube/feed?regionCode=CD");
    assert.equal(response.status, 200);
    assert.deepEqual(
      youtubeCalls.map((c) => c.params.regionCode),
      ["CD", "US"]
    );
  });

  test("un quota épuisé n'est pas retenté avec une autre région", async () => {
    youtubeReply = () => youtubeError(403, "quotaExceeded");
    const response = await call("/api/youtube/feed");
    assert.equal(response.status, 429);
    assert.equal((await response.json()).code, "quota_exceeded");
    assert.equal(youtubeCalls.length, 1);
  });

  test("une limite de débit côté YouTube devient 429 rate_limited", async () => {
    youtubeReply = () => youtubeError(403, "userRateLimitExceeded");
    const response = await call("/api/youtube/feed?regionCode=US");
    assert.equal(response.status, 429);
    assert.equal((await response.json()).code, "rate_limited");
  });

  test("une erreur YouTube inattendue devient 502 sans divulguer la clé", async () => {
    youtubeReply = () => youtubeError(500, "backendError", "Backend failure");
    const response = await call("/api/youtube/feed?regionCode=US");
    const text = await response.text();
    assert.equal(response.status, 502);
    assert.equal(JSON.parse(text).code, "upstream_error");
    assert.ok(!text.includes(API_KEY));
    assert.ok(logged.length > 0);
    assert.ok(logged.every((line) => !line.includes(API_KEY)));
    assert.equal(youtubeCalls.length, 1);
  });

  test("une réponse YouTube illisible devient 502", async () => {
    youtubeReply = () => new Response("<html>pas du JSON</html>", { status: 200 });
    const response = await call("/api/youtube/feed?regionCode=US");
    assert.equal(response.status, 502);
    assert.equal((await response.json()).code, "upstream_error");
  });

  test("des paramètres invalides sont refusés avant tout appel à YouTube", async () => {
    const invalid = ["categoryId=abc", "categoryId=1234", "pageToken=mauvais%20jeton", `pageToken=${"a".repeat(101)}`];
    for (const query of invalid) {
      const response = await call(`/api/youtube/feed?${query}`);
      assert.equal(response.status, 400, query);
      assert.equal((await response.json()).code, "bad_request");
    }
    assert.equal(youtubeCalls.length, 0);
  });

  test("sans clé d'API, le serveur signale une configuration incomplète", async () => {
    const response = await call("/api/youtube/feed", { env: {} });
    assert.equal(response.status, 500);
    assert.equal((await response.json()).code, "server_misconfigured");
    assert.equal(youtubeCalls.length, 0);
  });
});

// ---------- recherche ----------

describe("/api/youtube/search", () => {
  /** Réponse type : la recherche renvoie les identifiants, puis `videos` les détails (dans le désordre, exprès). */
  function searchReply(ids = [id(1), id(2)], next = "NEXT_S") {
    return ({ path, params }) => {
      if (path === "search") return jsonResponse({ items: ids.map((videoId) => ({ id: { videoId } })), nextPageToken: next });
      if (path === "videos") return jsonResponse({ items: params.id.split(",").reverse().map((videoId) => video(videoId)) });
      throw new Error(`appel inattendu : ${path}`);
    };
  }

  const withDb = (db, extra = {}) => ({ ...ENV, NOVASTREAM_DB: db, ...extra });
  const searchCount = () => youtubeCalls.filter((c) => c.path === "search").length;

  test("exige un texte de recherche", async () => {
    for (const path of ["/api/youtube/search", "/api/youtube/search?q=", "/api/youtube/search?q=%20%20"]) {
      const response = await call(path);
      assert.equal(response.status, 400, path);
      assert.equal((await response.json()).code, "bad_request");
    }
    assert.equal(youtubeCalls.length, 0);
  });

  test("cherche, puis complète avec durée et vues en gardant l'ordre de YouTube", async () => {
    youtubeReply = searchReply();
    const response = await call("/api/youtube/search?q=minecraft&regionCode=CD&categoryId=20");
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Cache-Control"), "public, max-age=300");

    const body = await response.json();
    assert.deepEqual(
      body.items.map((item) => item.id),
      [id(1), id(2)]
    );
    assert.equal(body.items[0].durationSeconds, "3723");
    assert.equal(body.nextPageToken, "NEXT_S");

    assert.deepEqual(
      youtubeCalls.map((c) => c.path),
      ["search", "videos"]
    );
    const [search, details] = youtubeCalls;
    assert.equal(search.params.type, "video");
    assert.equal(search.params.q, "minecraft");
    assert.equal(search.params.videoCategoryId, "20");
    assert.equal(search.params.maxResults, "12");
    assert.equal(details.params.id, `${id(1)},${id(2)}`);
  });

  test("tronque un texte de recherche trop long", async () => {
    youtubeReply = searchReply();
    await call(`/api/youtube/search?q=${"a".repeat(500)}`);
    assert.equal(youtubeCalls[0].params.q.length, 200);
  });

  test("une recherche déjà faite est servie depuis la base, sans nouvel appel à YouTube", async () => {
    const db = fakeDb();
    youtubeReply = searchReply();

    const first = await call("/api/youtube/search?q=Minecraft", { env: withDb(db) });
    assert.equal(youtubeCalls.length, 2);
    assert.equal(db.searchCache.size, 1);

    const second = await call("/api/youtube/search?q=minecraft", { env: withDb(db) }); // casse différente : même entrée
    assert.equal(youtubeCalls.length, 2);
    assert.equal(second.headers.get("Cache-Control"), "public, max-age=300");
    assert.deepEqual(await second.json(), await first.json());

    assert.equal(db.usage.get(quotaDay()), 1); // la lecture dans le cache ne consomme pas le plafond
    assert.deepEqual(db.unexpected, []);
  });

  test("garde le résultat six heures et nettoie les lignes périmées", async () => {
    const db = fakeDb();
    const nowSeconds = Math.floor(Date.now() / 1000);
    db.searchCache.set("ancienne", { body: "{}", expiresAt: nowSeconds - 10 });
    db.usage.set("2020-01-01", 40);
    youtubeReply = searchReply();

    await call("/api/youtube/search?q=nova", { env: withDb(db) });

    assert.deepEqual([...db.searchCache.keys()], ["search|CD|||nova"]);
    const { expiresAt } = db.searchCache.get("search|CD|||nova");
    assert.ok(Math.abs(expiresAt - (nowSeconds + 6 * 3600)) <= 5, "durée de conservation de six heures");
    assert.equal(db.usage.has("2020-01-01"), false);
    assert.deepEqual(db.unexpected, []);
  });

  test("distingue la région, la catégorie et la page dans le cache", async () => {
    const db = fakeDb();
    youtubeReply = searchReply();
    await call("/api/youtube/search?q=nova&regionCode=CD", { env: withDb(db) });
    await call("/api/youtube/search?q=nova&regionCode=FR", { env: withDb(db) });
    await call("/api/youtube/search?q=nova&regionCode=FR&categoryId=10", { env: withDb(db) });
    await call("/api/youtube/search?q=nova&regionCode=FR&categoryId=10&pageToken=P2", { env: withDb(db) });
    assert.equal(db.searchCache.size, 4);
    assert.equal(searchCount(), 4);
  });

  test("plafonne les recherches du jour pour préserver le quota YouTube", async () => {
    const db = fakeDb();
    const env = withDb(db, { SEARCH_DAILY_CAP: "2" });
    youtubeReply = searchReply();

    assert.equal((await call("/api/youtube/search?q=un", { env })).status, 200);
    assert.equal((await call("/api/youtube/search?q=deux", { env })).status, 200);

    const blocked = await call("/api/youtube/search?q=trois", { env });
    assert.equal(blocked.status, 429);
    assert.equal((await blocked.json()).code, "quota_exceeded");
    assert.equal(searchCount(), 2, "la troisième recherche n'atteint pas YouTube");

    // Les recherches déjà en cache restent disponibles une fois le plafond atteint.
    assert.equal((await call("/api/youtube/search?q=un", { env })).status, 200);
    assert.equal(searchCount(), 2);
  });

  test("le plafond par défaut est de 90 recherches par jour", async () => {
    const db = fakeDb();
    db.usage.set(quotaDay(), 90);
    youtubeReply = searchReply();
    const response = await call("/api/youtube/search?q=encore", { env: withDb(db) });
    assert.equal(response.status, 429);
    assert.equal(youtubeCalls.length, 0);
  });

  test("un plafond mal écrit retombe sur la valeur par défaut", async () => {
    const db = fakeDb();
    db.usage.set(quotaDay(), 89);
    youtubeReply = searchReply();
    const response = await call("/api/youtube/search?q=limite", { env: withDb(db, { SEARCH_DAILY_CAP: "beaucoup" }) });
    assert.equal(response.status, 200); // 90e recherche : encore permise
  });

  test("continue sans cache ni plafond si la base est indisponible", async () => {
    const db = fakeDb({ broken: true });
    youtubeReply = searchReply();
    const response = await call("/api/youtube/search?q=nova", { env: withDb(db) });
    assert.equal(response.status, 200);
    assert.equal((await response.json()).items.length, 2);
    assert.ok(logged.some((line) => line.includes("D1 unavailable")));
  });

  test("fonctionne sans base D1", async () => {
    youtubeReply = searchReply();
    const response = await call("/api/youtube/search?q=nova");
    assert.equal(response.status, 200);
    assert.equal((await response.json()).items.length, 2);
  });

  test("ne met pas en cache une recherche sans résultat", async () => {
    const db = fakeDb();
    youtubeReply = () => jsonResponse({ items: [] });
    const response = await call("/api/youtube/search?q=zzzzzz", { env: withDb(db) });
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { items: [], nextPageToken: null });
    assert.equal(db.searchCache.size, 0);
    assert.equal(youtubeCalls.length, 1); // pas d'appel « videos » pour une liste vide
  });

  test("un quota YouTube épuisé pendant la recherche devient 429 quota_exceeded", async () => {
    youtubeReply = () => youtubeError(403, "dailyLimitExceeded");
    const response = await call("/api/youtube/search?q=nova");
    assert.equal(response.status, 429);
    assert.equal((await response.json()).code, "quota_exceeded");
  });
});

// ---------- vidéos par identifiants ----------

describe("/api/youtube/videos", () => {
  test("renvoie les vidéos dans l'ordre demandé, sans doublon", async () => {
    youtubeReply = ({ params }) => jsonResponse({ items: params.id.split(",").reverse().map((videoId) => video(videoId)) });
    const response = await call(`/api/youtube/videos?ids=${id(3)},${id(1)},${id(2)},${id(1)}`);
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Cache-Control"), "public, max-age=300");

    const body = await response.json();
    assert.deepEqual(
      body.items.map((item) => item.id),
      [id(3), id(1), id(2)]
    );
    assert.equal(body.nextPageToken, null);
    assert.equal(youtubeCalls.length, 1);
    assert.equal(youtubeCalls[0].params.id, `${id(3)},${id(1)},${id(2)}`);
  });

  test("omet les vidéos que YouTube ne connaît plus", async () => {
    youtubeReply = () => jsonResponse({ items: [video(id(2))] });
    const body = await (await call(`/api/youtube/videos?ids=${id(1)},${id(2)}`)).json();
    assert.deepEqual(
      body.items.map((item) => item.id),
      [id(2)]
    );
  });

  test("refuse les listes vides, trop longues ou mal formées", async () => {
    const tooMany = Array.from({ length: 51 }, (_, index) => id(index)).join(",");
    const invalid = ["", "ids=", "ids=,,", "ids=court", `ids=${id(1)},pas%20valide!`, `ids=${id(1)},${"x".repeat(12)}`, `ids=${tooMany}`];
    for (const query of invalid) {
      const response = await call(`/api/youtube/videos?${query}`);
      assert.equal(response.status, 400, query);
      assert.equal((await response.json()).code, "bad_request");
    }
    assert.equal(youtubeCalls.length, 0);
  });

  test("accepte exactement 50 identifiants", async () => {
    const ids = Array.from({ length: 50 }, (_, index) => id(index));
    youtubeReply = ({ params }) => jsonResponse({ items: params.id.split(",").map((videoId) => video(videoId)) });
    const response = await call(`/api/youtube/videos?ids=${ids.join(",")}`);
    assert.equal(response.status, 200);
    assert.equal((await response.json()).items.length, 50);
  });
});

// ---------- photos des chaînes et « J'aime » ----------

describe("photos des chaînes", () => {
  const feedOf = (...items) => {
    youtubeReply = () => jsonResponse({ items });
  };

  test("un seul appel « channels » (part=snippet) pour toutes les chaînes de la page, sans doublon", async () => {
    feedOf(
      video(id(1), { channelId: "UC_a" }),
      video(id(2), { channelId: "UC_b" }),
      video(id(3), { channelId: "UC_a" })
    );
    const body = await (await call("/api/youtube/feed")).json();

    assert.equal(channelCalls.length, 1);
    const [{ params }] = channelCalls;
    assert.equal(params.part, "snippet");
    assert.equal(params.id, "UC_a,UC_b");
    assert.equal(params.key, API_KEY);
    assert.deepEqual(
      body.items.map((item) => item.channelThumbnailUrl),
      [avatarUrl("UC_a"), avatarUrl("UC_b"), avatarUrl("UC_a")]
    );
  });

  test("choisit la taille moyenne, sinon la grande, sinon la petite", async () => {
    feedOf(
      video(id(1), { channelId: "UC_m" }),
      video(id(2), { channelId: "UC_h" }),
      video(id(3), { channelId: "UC_d" })
    );
    channelsReply = () =>
      jsonResponse({
        items: [
          channel("UC_m"),
          channel("UC_h", { high: { url: "https://yt3.ggpht.com/high" }, default: { url: "https://yt3.ggpht.com/default" } }),
          channel("UC_d", { default: { url: "https://yt3.ggpht.com/default-only" } }),
        ],
      });
    const body = await (await call("/api/youtube/feed")).json();
    assert.deepEqual(
      body.items.map((item) => item.channelThumbnailUrl),
      [avatarUrl("UC_m"), "https://yt3.ggpht.com/high", "https://yt3.ggpht.com/default-only"]
    );
  });

  test("n'accepte que des adresses https", async () => {
    feedOf(video(id(1), { channelId: "UC_http" }), video(id(2), { channelId: "UC_js" }));
    channelsReply = () =>
      jsonResponse({
        items: [
          channel("UC_http", { medium: { url: "http://yt3.ggpht.com/pas-securise" } }),
          channel("UC_js", { medium: { url: "javascript:alert(1)" } }),
        ],
      });
    const body = await (await call("/api/youtube/feed")).json();
    assert.deepEqual(
      body.items.map((item) => item.channelThumbnailUrl),
      ["", ""]
    );
  });

  test("une chaîne inconnue de YouTube reste sans photo, les autres gardent la leur", async () => {
    feedOf(video(id(1), { channelId: "UC_ok" }), video(id(2), { channelId: "UC_supprimee" }));
    channelsReply = () => jsonResponse({ items: [channel("UC_ok")] });
    const body = await (await call("/api/youtube/feed")).json();
    assert.deepEqual(
      body.items.map((item) => item.channelThumbnailUrl),
      [avatarUrl("UC_ok"), ""]
    );
  });

  test("si « channels » échoue, les vidéos sont tout de même servies, sans photo", async () => {
    feedOf(video(id(1)), video(id(2)));
    channelsReply = () => youtubeError(403, "quotaExceeded");
    const response = await call("/api/youtube/feed");
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.equal(body.items.length, 2);
    assert.deepEqual(
      body.items.map((item) => item.channelThumbnailUrl),
      ["", ""]
    );
    assert.ok(logged.some((line) => line.includes("Channel info unavailable")));
  });

  test("une réponse « channels » illisible ou en panne réseau ne casse rien et ne divulgue pas la clé", async () => {
    feedOf(video(id(1)));
    channelsReply = () => new Response("<html>pas du JSON</html>", { status: 200 });
    assert.equal((await call("/api/youtube/feed")).status, 200);

    globalThis.caches = undefined;
    channelsReply = () => {
      throw new Error(`réseau coupé : https://www.googleapis.com/youtube/v3/channels?key=${API_KEY}`);
    };
    const response = await call("/api/youtube/feed?regionCode=FR");
    assert.equal(response.status, 200);
    assert.equal((await response.json()).items[0].channelThumbnailUrl, "");
    assert.ok(logged.length >= 1);
  });

  test("les vidéos par identifiants et les recherches ont aussi la photo de leur chaîne", async () => {
    youtubeReply = ({ path, params }) =>
      path === "search"
        ? jsonResponse({ items: [{ id: { videoId: id(1) } }], nextPageToken: null })
        : jsonResponse({ items: params.id.split(",").map((videoId) => video(videoId, { channelId: "UC_x" })) });

    const byIds = await (await call(`/api/youtube/videos?ids=${id(1)},${id(2)}`)).json();
    assert.deepEqual(
      byIds.items.map((item) => item.channelThumbnailUrl),
      [avatarUrl("UC_x"), avatarUrl("UC_x")]
    );
    assert.equal(channelCalls.length, 1);
    assert.equal(channelCalls[0].params.id, "UC_x");

    const searched = await (await call("/api/youtube/search?q=nova")).json();
    assert.equal(searched.items[0].channelThumbnailUrl, avatarUrl("UC_x"));
    assert.equal(channelCalls.length, 2);
  });

  test("50 vidéos de 50 chaînes différentes : toujours un seul appel « channels »", async () => {
    const ids = Array.from({ length: 50 }, (_, index) => id(index));
    youtubeReply = ({ params }) =>
      jsonResponse({ items: params.id.split(",").map((videoId, index) => video(videoId, { channelId: `UC_${index}` })) });
    const body = await (await call(`/api/youtube/videos?ids=${ids.join(",")}`)).json();
    assert.equal(channelCalls.length, 1);
    assert.equal(channelCalls[0].params.id.split(",").length, 50);
    assert.ok(body.items.every((item) => item.channelThumbnailUrl.startsWith("https://")));
  });

  test("une recherche gardée en base garde aussi les photos, sans nouvel appel « channels »", async () => {
    const db = fakeDb();
    youtubeReply = ({ path, params }) =>
      path === "search"
        ? jsonResponse({ items: [{ id: { videoId: id(1) } }], nextPageToken: null })
        : jsonResponse({ items: params.id.split(",").map((videoId) => video(videoId)) });
    const env = { ...ENV, NOVASTREAM_DB: db };

    await call("/api/youtube/search?q=nova", { env });
    const again = await (await call("/api/youtube/search?q=nova", { env })).json();
    assert.equal(again.items[0].channelThumbnailUrl, avatarUrl("UC_channel"));
    assert.equal(channelCalls.length, 1);
  });

  test("une page déjà en cache de bord ne redemande pas les photos", async () => {
    installFakeEdgeCache();
    feedOf(video(id(1)));
    await call("/api/youtube/feed?regionCode=CD");
    await call("/api/youtube/feed?regionCode=CD");
    assert.equal(youtubeCalls.length, 1);
    assert.equal(channelCalls.length, 1);
  });
});

describe("nombre de « J'aime »", () => {
  test("est transmis tel quel, et vide quand la chaîne le masque", async () => {
    youtubeReply = () => jsonResponse({ items: [video(id(1), { likes: "149000" }), video(id(2), { likes: null }), video(id(3), { likes: "0" })] });
    const body = await (await call("/api/youtube/feed")).json();
    assert.deepEqual(
      body.items.map((item) => item.likeCount),
      ["149000", "", "0"]
    );
  });
});

// ---------- protection contre les abus ----------

// ---------- catégorie ----------

describe("catégorie des vidéos", () => {
  test("transmet la catégorie de chaque vidéo (l'application s'en sert pour apprendre les centres d'intérêt)", async () => {
    youtubeReply = () => jsonResponse({ items: [video(id(1), { categoryId: "10" }), video(id(2))] });
    const { items } = await (await call("/api/youtube/feed")).json();
    assert.equal(items[0].categoryId, "10");
    assert.equal(items[1].categoryId, "");
  });

  test("n'expose plus aucun champ de direct : l'onglet « En direct » n'existe plus", async () => {
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    const { items } = await (await call("/api/youtube/feed")).json();
    for (const field of ["live", "liveViewers", "scheduledStart"]) assert.equal(field in items[0], false, field);
    const response = await call("/api/youtube/live");
    assert.equal(response.status, 404);
  });

  test("une catégorie sans liste populaire donne une liste vide, pas une erreur", async () => {
    youtubeReply = () => youtubeError(404, "videoChartNotFound");
    const response = await call("/api/youtube/feed?categoryId=29&regionCode=CD");
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { items: [], nextPageToken: null });
    assert.deepEqual(
      youtubeCalls.map((c) => c.params.regionCode),
      ["CD", "US"],
      "on essaie aussi les États-Unis avant de conclure"
    );
  });

  test("si seuls les États-Unis ont la liste de cette catégorie, on la prend", async () => {
    youtubeReply = ({ params }) =>
      params.regionCode === "CD" ? youtubeError(404, "videoChartNotFound") : jsonResponse({ items: [video(id(1))] });
    const body = await (await call("/api/youtube/feed?categoryId=29&regionCode=CD")).json();
    assert.equal(body.items.length, 1);
  });
});

// ---------- rapprochement des vidéos (langue, pays, mots-clés) ----------

describe("informations pour rapprocher les vidéos", () => {
  test("transmet la langue, les mots-clés, le pays de la chaîne et le nombre de commentaires", async () => {
    youtubeReply = () =>
      jsonResponse({
        items: [video(id(1), { language: "fr", tags: ["Fally Ipupa", " rumba ", "Fally Ipupa", "", 42], comments: "1234" })],
      });
    channelsReply = () => jsonResponse({ items: [channel("UC_channel", undefined, "CD")] });
    const { items } = await (await call("/api/youtube/feed")).json();
    assert.equal(items[0].language, "fr");
    assert.deepEqual(items[0].tags, ["Fally Ipupa", "rumba"]);
    assert.equal(items[0].channelCountry, "CD");
    assert.equal(items[0].commentCount, "1234");
    assert.equal(items[0].channelThumbnailUrl, avatarUrl("UC_channel"));
  });

  test("n'invente rien : langue invalide, pays invalide et trop de mots-clés sont ramenés à des valeurs sûres", async () => {
    const tags = Array.from({ length: 30 }, (_, n) => `mot${n}`);
    youtubeReply = () => jsonResponse({ items: [video(id(1), { language: "<script>", tags })] });
    channelsReply = () => jsonResponse({ items: [channel("UC_channel", undefined, "congo")] });
    const { items } = await (await call("/api/youtube/feed")).json();
    assert.equal(items[0].language, "");
    assert.equal(items[0].channelCountry, "");
    assert.equal(items[0].tags.length, 8);
  });

  test("une chaîne avec pays mais sans photo reste connue par son pays", async () => {
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    channelsReply = () => jsonResponse({ items: [channel("UC_channel", {}, "BI")] });
    const { items } = await (await call("/api/youtube/feed")).json();
    assert.equal(items[0].channelCountry, "BI");
    assert.equal(items[0].channelThumbnailUrl, "");
  });
});

// ---------- commentaires ----------

const commentSnippet = (n, extra = {}) => ({
  authorDisplayName: `@auteur${n}`,
  authorProfileImageUrl: `https://yt3.ggpht.com/auteur${n}=s48-c-k-c0x00ffffff-no-rj`,
  textDisplay: `Commentaire ${n}`,
  likeCount: n * 10,
  publishedAt: "2026-12-01T10:00:00Z",
  ...extra,
});

const thread = (n, { replies = [], total = replies.length } = {}) => ({
  id: `Ugx_thread_${n}_AaABAg`,
  snippet: { topLevelComment: { id: `Ugx_thread_${n}_AaABAg`, snippet: commentSnippet(n) }, totalReplyCount: total },
  ...(replies.length ? { replies: { comments: replies } } : {}),
});

describe("/api/youtube/comments", () => {
  test("renvoie les commentaires populaires au format de l'application (texte brut, 20 par page)", async () => {
    const reply = { id: "Ugx_thread_1_AaABAg.9abc", snippet: commentSnippet(7) };
    youtubeReply = () =>
      jsonResponse({ items: [thread(1, { replies: [reply], total: 5 }), thread(2)], nextPageToken: "NEXT_COMMENTS" });

    const response = await call(`/api/youtube/comments?videoId=${id(1)}`);
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Cache-Control"), "public, max-age=300");
    const body = await response.json();
    assert.equal(body.nextPageToken, "NEXT_COMMENTS");
    assert.equal(body.disabled, false);
    assert.deepEqual(body.items[0], {
      id: "Ugx_thread_1_AaABAg",
      author: "@auteur1",
      authorImageUrl: "https://yt3.ggpht.com/auteur1=s48-c-k-c0x00ffffff-no-rj",
      text: "Commentaire 1",
      likeCount: "10",
      publishedAt: "2026-12-01T10:00:00Z",
      replyCount: "5",
      replies: [
        {
          id: "Ugx_thread_1_AaABAg.9abc",
          author: "@auteur7",
          authorImageUrl: "https://yt3.ggpht.com/auteur7=s48-c-k-c0x00ffffff-no-rj",
          text: "Commentaire 7",
          likeCount: "70",
          publishedAt: "2026-12-01T10:00:00Z",
        },
      ],
    });
    assert.deepEqual(body.items[1].replies, []);
    assert.equal(body.items[1].replyCount, "0");

    assert.equal(youtubeCalls.length, 1);
    const [{ path, params }] = youtubeCalls;
    assert.equal(path, "commentThreads");
    assert.equal(params.part, "snippet,replies");
    assert.equal(params.videoId, id(1));
    assert.equal(params.order, "relevance");
    assert.equal(params.maxResults, "20");
    assert.equal(params.textFormat, "plainText");
    assert.equal(params.key, API_KEY);
    assert.equal(channelCalls.length, 0);
  });

  test("les commentaires récents et la page suivante sont demandés tels quels à YouTube", async () => {
    youtubeReply = () => jsonResponse({ items: [thread(1)] });
    const token = "Z2V0X25ld2VzdF9maXJzdC0tQ2dnSWdBUVZGN2ZST0NJVENJVGc2cV9hLWtJTURGUUFBQUFBZEFBQUFBQkFB".repeat(2);
    const response = await call(`/api/youtube/comments?videoId=${id(1)}&order=time&pageToken=${token}`);
    assert.equal(response.status, 200);
    assert.equal(youtubeCalls[0].params.order, "time");
    assert.equal(youtubeCalls[0].params.pageToken, token);
    assert.equal((await response.json()).nextPageToken, null);
  });

  test("des commentaires désactivés donnent une liste vide marquée « disabled », pas une erreur", async () => {
    youtubeReply = () => youtubeError(403, "commentsDisabled", "The video identified by the videoId parameter has disabled comments.");
    const response = await call(`/api/youtube/comments?videoId=${id(1)}`);
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { items: [], nextPageToken: null, disabled: true });
  });

  test("une vidéo introuvable donne 404", async () => {
    youtubeReply = () => youtubeError(404, "videoNotFound");
    const response = await call(`/api/youtube/comments?videoId=${id(1)}`);
    assert.equal(response.status, 404);
    assert.equal((await response.json()).code, "not_found");
  });

  test("le quota épuisé est signalé comme pour les autres routes", async () => {
    youtubeReply = () => youtubeError(403, "quotaExceeded");
    const response = await call(`/api/youtube/comments?videoId=${id(1)}`);
    assert.equal(response.status, 429);
    assert.equal((await response.json()).code, "quota_exceeded");
  });

  test("refuse un identifiant, un tri ou un jeton invalides sans interroger YouTube", async () => {
    for (const query of [
      "",
      "videoId=trop-court",
      `videoId=${id(1)}&order=hasard`,
      `videoId=${id(1)}&pageToken=a b`,
      `videoId=${id(1)}&pageToken=${"x".repeat(401)}`,
    ]) {
      const response = await call(`/api/youtube/comments?${query}`);
      assert.equal(response.status, 400, query);
    }
    assert.equal(youtubeCalls.length, 0);
  });

  test("ne divulgue pas la clé d'API en cas d'erreur de YouTube", async () => {
    youtubeReply = () => youtubeError(500, "backendError", "Backend failure");
    const response = await call(`/api/youtube/comments?videoId=${id(1)}`);
    assert.equal(response.status, 502);
    assert.ok(!(await response.text()).includes(API_KEY));
    assert.ok(logged.length > 0);
    assert.ok(logged.every((line) => !line.includes(API_KEY)));
  });
});

describe("/api/youtube/replies", () => {
  test("renvoie les réponses d'un commentaire, 50 par page", async () => {
    youtubeReply = () =>
      jsonResponse({
        items: [{ id: "Ugx_thread_1_AaABAg.9abc", snippet: commentSnippet(3) }, { id: "", snippet: commentSnippet(4) }],
        nextPageToken: "MORE_REPLIES",
      });
    const response = await call("/api/youtube/replies?parentId=Ugx_thread_1_AaABAg");
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.equal(body.items.length, 1);
    assert.equal(body.items[0].text, "Commentaire 3");
    assert.equal(body.nextPageToken, "MORE_REPLIES");
    const [{ path, params }] = youtubeCalls;
    assert.equal(path, "comments");
    assert.equal(params.parentId, "Ugx_thread_1_AaABAg");
    assert.equal(params.maxResults, "50");
    assert.equal(params.textFormat, "plainText");
  });

  test("refuse un identifiant de commentaire invalide", async () => {
    for (const query of ["", "parentId=court", "parentId=Ugx%20avec%20espaces%20xxxx", "parentId=Ugx_thread_1_AaABAg&pageToken=!"]) {
      assert.equal((await call(`/api/youtube/replies?${query}`)).status, 400, query);
    }
    assert.equal(youtubeCalls.length, 0);
  });
});

// ---------- recherche avec listes de lecture ----------

describe("recherche : vidéos et listes de lecture", () => {
  const PL = "PLabcdefghij1234567890";
  const withDb = (db, extra = {}) => ({ ...ENV, NOVASTREAM_DB: db, ...extra });

  const playlistSnippet = {
    title: "Mix - Titre (extrait de la recherche)",
    channelTitle: "Chaîne du mix",
    channelId: "UC_mix",
    thumbnails: { high: { url: "https://i.ytimg.com/vi/mix/hqdefault.jpg" } },
  };

  /** Recherche : une vidéo, une liste de lecture, une vidéo (dans cet ordre) ; « playlists » : 23 vidéos. */
  function mixedReply({ playlistsFail = false } = {}) {
    return ({ path, params }) => {
      if (path === "search") {
        return jsonResponse({
          items: [
            { id: { kind: "youtube#video", videoId: id(1) } },
            { id: { kind: "youtube#playlist", playlistId: PL }, snippet: playlistSnippet },
            { id: { kind: "youtube#video", videoId: id(2) } },
          ],
          nextPageToken: "NEXT_M",
        });
      }
      if (path === "videos") return jsonResponse({ items: params.id.split(",").reverse().map((videoId) => video(videoId)) });
      if (path === "playlists") {
        if (playlistsFail) return youtubeError(500, "backendError");
        return jsonResponse({
          items: [{ id: PL, snippet: { ...playlistSnippet, title: "Mix - Titre" }, contentDetails: { itemCount: 23 } }],
        });
      }
      throw new Error(`appel inattendu : ${path}`);
    };
  }

  const paths = () => youtubeCalls.map((c) => c.path).sort();

  test("scope=all : vidéos et listes mélangées, dans l'ordre de YouTube", async () => {
    youtubeReply = mixedReply();
    const response = await call("/api/youtube/search?q=darasa&scope=all");
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.deepEqual(
      body.items.map((item) => [item.kind, item.id]),
      [
        ["video", id(1)],
        ["playlist", PL],
        ["video", id(2)],
      ]
    );
    assert.deepEqual(body.items[1], {
      kind: "playlist",
      id: PL,
      title: "Mix - Titre",
      channelTitle: "Chaîne du mix",
      channelId: "UC_mix",
      channelThumbnailUrl: avatarUrl("UC_mix"),
      thumbnailUrl: "https://i.ytimg.com/vi/mix/hqdefault.jpg",
      itemCount: "23",
    });
    assert.equal(body.nextPageToken, "NEXT_M");
    assert.deepEqual(channelCalls.map((c) => c.params.id).sort(), ["UC_channel", "UC_mix"], "photos des vidéos puis des listes");

    const search = youtubeCalls.find((c) => c.path === "search");
    assert.equal(search.params.type, "video,playlist");
    assert.deepEqual(paths(), ["playlists", "search", "videos"], "un seul appel pour toutes les listes");
    assert.equal(youtubeCalls.find((c) => c.path === "playlists").params.id, PL);
    assert.equal(youtubeCalls.find((c) => c.path === "videos").params.id, `${id(1)},${id(2)}`);
  });

  test("la catégorie n'est pas transmise à YouTube avec des listes de lecture (il la refuserait)", async () => {
    youtubeReply = mixedReply();
    await call("/api/youtube/search?q=darasa&scope=all&categoryId=10");
    assert.equal(youtubeCalls.find((c) => c.path === "search").params.videoCategoryId, undefined);
  });

  test("scope=playlists : listes seules, sans appel « videos »", async () => {
    youtubeReply = ({ path }) => {
      if (path === "search") return jsonResponse({ items: [{ id: { kind: "youtube#playlist", playlistId: PL }, snippet: playlistSnippet }] });
      if (path === "playlists") return jsonResponse({ items: [{ id: PL, snippet: playlistSnippet, contentDetails: { itemCount: 5 } }] });
      throw new Error(`appel inattendu : ${path}`);
    };
    const body = await (await call("/api/youtube/search?q=darasa&scope=playlists")).json();
    assert.deepEqual(
      body.items.map((item) => [item.kind, item.itemCount]),
      [["playlist", "5"]]
    );
    assert.equal(youtubeCalls[0].params.type, "playlist");
    assert.deepEqual(paths(), ["playlists", "search"]);
  });

  test("sans liste de lecture dans les résultats, aucun appel « playlists »", async () => {
    youtubeReply = ({ path, params }) =>
      path === "search"
        ? jsonResponse({ items: [{ id: { videoId: id(1) } }] })
        : jsonResponse({ items: params.id.split(",").map((videoId) => video(videoId)) });
    const body = await (await call("/api/youtube/search?q=nova&scope=all")).json();
    assert.equal(body.items.length, 1);
    assert.deepEqual(paths(), ["search", "videos"]);
  });

  test("si « playlists » échoue, la liste est servie avec ce que la recherche a donné, sans nombre de vidéos", async () => {
    youtubeReply = mixedReply({ playlistsFail: true });
    const response = await call("/api/youtube/search?q=darasa&scope=all");
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.deepEqual(
      body.items.map((item) => item.id),
      [id(1), PL, id(2)]
    );
    assert.equal(body.items[1].title, "Mix - Titre (extrait de la recherche)");
    assert.equal(body.items[1].itemCount, "");
    assert.equal(body.items[1].channelThumbnailUrl, avatarUrl("UC_mix"), "la chaîne vient de la recherche : sa photo reste donnée");
    assert.ok(logged.every((line) => !line.includes(API_KEY)));
  });

  test("chaque liste porte la photo de sa chaîne : un seul appel « channels » pour toutes les listes, sans doublon", async () => {
    const PL2 = "PLzyxwvutsrq0987654321";
    const PL3 = "PLmnopqrstuv1122334455";
    const snippetOf = (channelId) => ({ ...playlistSnippet, channelId, channelTitle: `Chaîne ${channelId}` });
    const channelOfList = { [PL]: "UC_a", [PL2]: "UC_b", [PL3]: "UC_a" };
    youtubeReply = ({ path }) => {
      if (path === "search") {
        return jsonResponse({
          items: Object.entries(channelOfList).map(([playlistId, channelId]) => ({
            id: { kind: "youtube#playlist", playlistId },
            snippet: snippetOf(channelId),
          })),
        });
      }
      if (path === "playlists") {
        return jsonResponse({
          items: Object.entries(channelOfList).map(([playlistId, channelId]) => ({
            id: playlistId,
            snippet: snippetOf(channelId),
            contentDetails: { itemCount: 3 },
          })),
        });
      }
      throw new Error(`appel inattendu : ${path}`);
    };
    const body = await (await call("/api/youtube/search?q=darasa&scope=playlists")).json();
    assert.deepEqual(
      body.items.map((item) => item.channelThumbnailUrl),
      [avatarUrl("UC_a"), avatarUrl("UC_b"), avatarUrl("UC_a")]
    );
    assert.equal(channelCalls.length, 1);
    assert.equal(channelCalls[0].params.part, "snippet");
    assert.equal(channelCalls[0].params.id, "UC_a,UC_b");
    assert.deepEqual(paths(), ["playlists", "search"]);
  });

  test("si « channels » échoue, les listes sont servies sans photo de chaîne, sans divulguer la clé", async () => {
    youtubeReply = mixedReply();
    channelsReply = () => youtubeError(403, "quotaExceeded");
    const response = await call("/api/youtube/search?q=darasa&scope=all");
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.equal(body.items[1].kind, "playlist");
    assert.equal(body.items[1].channelThumbnailUrl, "");
    assert.equal(body.items[1].itemCount, "23");
    assert.equal(body.items[1].title, "Mix - Titre");
    assert.ok(logged.every((line) => !line.includes(API_KEY)));
  });

  test("sans « scope », la recherche reste une recherche de vidéos seules, comme avant", async () => {
    youtubeReply = ({ path, params }) =>
      path === "search"
        ? jsonResponse({ items: [{ id: { videoId: id(1) } }] })
        : jsonResponse({ items: params.id.split(",").map((videoId) => video(videoId)) });
    await call("/api/youtube/search?q=nova");
    assert.equal(youtubeCalls[0].params.type, "video");
  });

  test("une portée inconnue est refusée avant tout appel à YouTube", async () => {
    for (const scope of ["tout", "VIDEOS", "constructor", "__proto__", "toString"]) {
      const response = await call(`/api/youtube/search?q=nova&scope=${scope}`);
      assert.equal(response.status, 400, scope);
      assert.equal((await response.json()).code, "bad_request");
    }
    assert.equal(youtubeCalls.length, 0);
  });

  test("chaque portée a sa propre entrée dans le cache", async () => {
    const db = fakeDb();
    youtubeReply = mixedReply();
    await call("/api/youtube/search?q=Nova", { env: withDb(db) });
    await call("/api/youtube/search?q=Nova&scope=all", { env: withDb(db) });
    await call("/api/youtube/search?q=Nova&scope=playlists", { env: withDb(db) });
    assert.deepEqual(
      [...db.searchCache.keys()].sort(),
      ["search-all|CD|||nova", "search-playlists|CD|||nova", "search|CD|||nova"].sort()
    );
  });

  test("une recherche mélangée gardée en base garde aussi les listes de lecture", async () => {
    const db = fakeDb();
    youtubeReply = mixedReply();
    const first = await (await call("/api/youtube/search?q=nova&scope=all", { env: withDb(db) })).json();
    const callsBefore = youtubeCalls.length;
    const second = await (await call("/api/youtube/search?q=nova&scope=all", { env: withDb(db) })).json();
    assert.equal(youtubeCalls.length, callsBefore);
    assert.deepEqual(second, first);
  });
});

// ---------- une liste de lecture ----------

describe("/api/youtube/playlist", () => {
  const PL = "PLabcdefghij1234567890";

  function playlistReply({ entries = [id(1), id(2)], next = "NEXT_P", infoFails = false } = {}) {
    return ({ path, params }) => {
      if (path === "playlistItems") {
        return jsonResponse({
          items: entries.map((videoId) => ({ contentDetails: videoId === null ? {} : { videoId } })),
          nextPageToken: next,
        });
      }
      if (path === "playlists") {
        if (infoFails) return youtubeError(500, "backendError");
        return jsonResponse({
          items: [
            {
              id: PL,
              snippet: {
                title: "Ma liste",
                channelTitle: "Ma chaîne",
                channelId: "UC_channel",
                thumbnails: { high: { url: "https://i.ytimg.com/vi/a/hqdefault.jpg" } },
              },
              contentDetails: { itemCount: 2 },
            },
          ],
        });
      }
      if (path === "videos") return jsonResponse({ items: params.id.split(",").reverse().map((videoId) => video(videoId)) });
      throw new Error(`appel inattendu : ${path}`);
    };
  }

  test("première page : les informations de la liste, ses vidéos dans l'ordre et la page suivante", async () => {
    youtubeReply = playlistReply();
    const response = await call(`/api/youtube/playlist?id=${PL}`);
    assert.equal(response.status, 200);
    assert.equal(response.headers.get("Cache-Control"), "public, max-age=300");
    const body = await response.json();
    assert.deepEqual(
      body.items.map((item) => item.id),
      [id(1), id(2)]
    );
    assert.equal(body.items[0].kind, "video");
    assert.equal(body.nextPageToken, "NEXT_P");
    assert.deepEqual(body.playlist, {
      kind: "playlist",
      id: PL,
      title: "Ma liste",
      channelTitle: "Ma chaîne",
      channelId: "UC_channel",
      channelThumbnailUrl: "", // l'écran d'une liste n'affiche pas la photo de la chaîne : pas d'appel « channels » pour elle
      thumbnailUrl: "https://i.ytimg.com/vi/a/hqdefault.jpg",
      itemCount: "2",
    });

    const page = youtubeCalls.find((c) => c.path === "playlistItems");
    assert.equal(page.params.playlistId, PL);
    assert.equal(page.params.part, "contentDetails");
    assert.equal(page.params.maxResults, "25");
    assert.equal(page.params.pageToken, undefined);
  });

  test("pages suivantes : pas de nouvel appel pour les informations de la liste", async () => {
    youtubeReply = playlistReply({ next: null });
    const body = await (await call(`/api/youtube/playlist?id=${PL}&pageToken=PAGE_2`)).json();
    assert.equal(body.playlist, null);
    assert.equal(body.nextPageToken, null);
    assert.equal(youtubeCalls.filter((c) => c.path === "playlists").length, 0);
    assert.equal(youtubeCalls.find((c) => c.path === "playlistItems").params.pageToken, "PAGE_2");
  });

  test("ignore les entrées privées ou supprimées (sans identifiant valide) et les doublons", async () => {
    youtubeReply = playlistReply({ entries: [id(1), null, "pas-valide", id(1), id(2)] });
    const body = await (await call(`/api/youtube/playlist?id=${PL}`)).json();
    assert.deepEqual(
      body.items.map((item) => item.id),
      [id(1), id(2)]
    );
    assert.equal(youtubeCalls.find((c) => c.path === "videos").params.id, `${id(1)},${id(2)}`);
  });

  test("une liste vide : aucune vidéo, aucun appel « videos »", async () => {
    youtubeReply = playlistReply({ entries: [], next: null });
    const body = await (await call(`/api/youtube/playlist?id=${PL}`)).json();
    assert.deepEqual(body.items, []);
    assert.equal(youtubeCalls.filter((c) => c.path === "videos").length, 0);
  });

  test("si les informations de la liste sont indisponibles, ses vidéos sont tout de même servies", async () => {
    youtubeReply = playlistReply({ infoFails: true });
    const response = await call(`/api/youtube/playlist?id=${PL}`);
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.equal(body.playlist, null);
    assert.equal(body.items.length, 2);
    assert.ok(logged.every((line) => !line.includes(API_KEY)));
  });

  test("une liste supprimée ou privée devient 404 not_found", async () => {
    for (const reason of ["playlistNotFound", "playlistForbidden"]) {
      youtubeReply = () => youtubeError(404, reason);
      const response = await call(`/api/youtube/playlist?id=${PL}`);
      assert.equal(response.status, 404, reason);
      assert.equal((await response.json()).code, "not_found");
    }
  });

  test("refuse un identifiant ou un jeton mal formé avant tout appel à YouTube", async () => {
    const invalid = ["", "id=", "id=court", `id=${"a".repeat(65)}`, `id=${PL}%20x`, `id=${PL}&pageToken=mauvais%20jeton`];
    for (const query of invalid) {
      const response = await call(`/api/youtube/playlist?${query}`);
      assert.equal(response.status, 400, query);
      assert.equal((await response.json()).code, "bad_request");
    }
    assert.equal(youtubeCalls.length, 0);
  });
});

describe("limite de débit", () => {
  test("refuse avec 429 et Retry-After quand la limite par adresse IP est dépassée", async () => {
    const limiter = fakeLimiter(false);
    const response = await call("/api/youtube/feed", {
      env: { ...ENV, RATE_LIMITER: limiter },
      headers: { "CF-Connecting-IP": "203.0.113.7" },
    });
    assert.equal(response.status, 429);
    assert.equal(response.headers.get("Retry-After"), "60");
    assert.equal((await response.json()).code, "rate_limited");
    assert.deepEqual(limiter.keys, ["203.0.113.7"]);
    assert.equal(youtubeCalls.length, 0);
  });

  test("laisse passer tant que la limite n'est pas atteinte", async () => {
    const limiter = fakeLimiter(true);
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    const response = await call("/api/youtube/feed", { env: { ...ENV, RATE_LIMITER: limiter } });
    assert.equal(response.status, 200);
    assert.deepEqual(limiter.keys, ["unknown"]); // pas d'en-tête d'adresse : clé de repli
  });

  test("ne bloque pas le service si le limiteur lui-même tombe en panne", async () => {
    const limiter = {
      limit: async () => {
        throw new Error("indisponible");
      },
    };
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    const response = await call("/api/youtube/feed", { env: { ...ENV, RATE_LIMITER: limiter } });
    assert.equal(response.status, 200);
  });
});

describe("cache Cloudflare", () => {
  test("sert la deuxième demande identique sans appeler YouTube", async () => {
    installFakeEdgeCache();
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    const first = await call("/api/youtube/feed?regionCode=CD");
    const second = await call("/api/youtube/feed?regionCode=CD");
    assert.equal(youtubeCalls.length, 1);
    assert.deepEqual(await second.json(), await first.json());
  });

  test("ne garde pas les erreurs", async () => {
    const store = installFakeEdgeCache();
    youtubeReply = () => youtubeError(500, "backendError");
    await call("/api/youtube/feed?regionCode=US");
    assert.equal(store.size, 0);
  });

  test("le limiteur de débit passe avant le cache", async () => {
    installFakeEdgeCache();
    youtubeReply = () => jsonResponse({ items: [video(id(1))] });
    await call("/api/youtube/feed"); // met la page en cache
    const response = await call("/api/youtube/feed", { env: { ...ENV, RATE_LIMITER: fakeLimiter(false) } });
    assert.equal(response.status, 429);
  });
});

// ---------- fonctions pures ----------

describe("parseYouTubeDuration", () => {
  const cases = [
    ["PT1H2M3S", 3723],
    ["PT45S", 45],
    ["PT10M", 600],
    ["PT2H", 7200],
    ["P1DT2H3M4S", 93784],
    ["P2D", 172800],
    ["PT0S", 0],
    ["P0D", 0], // direct en cours
    ["", 0],
    [undefined, 0],
    [null, 0],
    ["n'importe quoi", 0],
  ];
  for (const [input, expected] of cases) {
    test(`${JSON.stringify(input)} donne ${expected}`, () => {
      assert.equal(parseYouTubeDuration(input), expected);
    });
  }
});

describe("quotaDay", () => {
  test("le jour change à minuit, heure du Pacifique (hiver, UTC-8)", () => {
    assert.equal(quotaDay(Date.UTC(2026, 0, 1, 7, 59)), "2025-12-31");
    assert.equal(quotaDay(Date.UTC(2026, 0, 1, 8, 0)), "2026-01-01");
  });

  test("et en été (UTC-7)", () => {
    assert.equal(quotaDay(Date.UTC(2026, 6, 1, 6, 59)), "2026-06-30");
    assert.equal(quotaDay(Date.UTC(2026, 6, 1, 7, 0)), "2026-07-01");
  });
});
