// NovaStream API — Cloudflare Worker.
//
// Rôle : interroger l'API YouTube Data à la place de l'application (la clé d'API reste ici, jamais dans l'APK),
// économiser le quota de YouTube grâce à des caches, protéger le service contre les abus et publier la page
// publique /privacy. Il n'y a plus de connexion Google : l'application fonctionne sans compte.
import { renderPrivacyPage } from "./privacy.js";

const FEED_CACHE_SECONDS = 300; // même durée côté application (Cache-Control) et dans le cache Cloudflare
const SEARCH_CACHE_SECONDS = 6 * 60 * 60; // résultats de recherche gardés quelques heures (≤ 30 jours exigés par YouTube)
const LIVE_CACHE_SECONDS = 60 * 60; // la liste des directs coûte une recherche (100 unités) : refaite au plus une fois par heure
const USAGE_RETENTION_DAYS = 7;
const DEFAULT_REGION = "CD";
const FALLBACK_REGION = "US"; // région de repli quand « mostPopular » est vide pour le pays demandé
const MAX_RESULTS = 12;
const MAX_IDS = 50;
const PLAYLIST_PAGE_SIZE = 25; // vidéos d'une liste de lecture par page (même coût, 1 unité, quelle que soit la taille)
const VIDEO_PARTS = "snippet,contentDetails,statistics,liveStreamingDetails"; // « videos.list » : 1 unité, quelles que soient les parties

// Une recherche YouTube coûte 100 unités sur un quota gratuit de 10 000 par jour, soit 100 recherches par jour au total.
// On s'arrête à 90 pour garder de la marge aux autres appels (vidéos populaires, détails).
const DEFAULT_SEARCH_DAILY_CAP = 90;

const VIDEO_ID = /^[A-Za-z0-9_-]{11}$/;
const PAGE_TOKEN = /^[A-Za-z0-9_-]{1,100}$/;
const CATEGORY_ID = /^[0-9]{1,3}$/;
const REGION_CODE = /^[A-Z]{2}$/;
const PLAYLIST_ID = /^[A-Za-z0-9_-]{12,64}$/; // 13 pour un « Mix », 34 pour une liste classique ; jamais 11 (une vidéo)

/**
 * Ce que renvoie /api/youtube/search : « videos » (par défaut, comme avant), « all » (vidéos et listes de lecture
 * mélangées, dans l'ordre de YouTube) ou « playlists ». La catégorie n'existe que pour les vidéos.
 */
const SEARCH_TYPES = { videos: "video", all: "video,playlist", playlists: "playlist" };

// =====================================================
// RÉPONSES
// =====================================================

/** Erreur dont le message et le code sont affichables par l'application (« code » : voir classifyError côté Android). */
export class ApiError extends Error {
  constructor(status, code, message, headers = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.headers = headers;
  }
}

function json(data, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...extraHeaders,
    },
  });
}

/** Réponse 200 déjà sérialisée, que l'application et Cloudflare peuvent garder FEED_CACHE_SECONDS. */
function publicJson(text) {
  return new Response(text, {
    status: 200,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": `public, max-age=${FEED_CACHE_SECONDS}`,
      "X-Content-Type-Options": "nosniff",
    },
  });
}

function errorResponse(error) {
  if (error instanceof ApiError) {
    return json({ error: error.message, code: error.code }, error.status, error.headers);
  }
  console.error("Worker error:", error?.message);
  return json({ error: "Internal server error", code: "internal_error" }, 500);
}

// =====================================================
// YOUTUBE : OUTILS
// =====================================================

/** Durée ISO 8601 → secondes. Gère aussi les jours (P1DT2H3M4S). 0 si le format est inconnu. */
export function parseYouTubeDuration(duration) {
  const match = (duration || "").match(/^P(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$/);
  if (!match) return 0;
  return (
    Number(match[1] || 0) * 86400 +
    Number(match[2] || 0) * 3600 +
    Number(match[3] || 0) * 60 +
    Number(match[4] || 0)
  );
}

/** « live » (en direct), « upcoming » (programmé) ou chaîne vide pour une vidéo ordinaire ou un direct terminé. */
function liveState(video) {
  const state = video.snippet?.liveBroadcastContent;
  return state === "live" || state === "upcoming" ? state : "";
}

function mapVideo(video, avatars = new Map()) {
  const thumbnails = video.snippet?.thumbnails || {};
  const channelId = video.snippet?.channelId || "";
  const live = liveState(video);
  return {
    kind: "video",
    id: video.id || "",
    // Catégorie YouTube (musique, sport…) : l'application s'en sert pour retenir ce qui intéresse l'utilisateur, sur son téléphone.
    categoryId: video.snippet?.categoryId || "",
    live,
    liveViewers: live === "live" ? String(video.liveStreamingDetails?.concurrentViewers ?? "") : "",
    scheduledStart: live === "upcoming" ? video.liveStreamingDetails?.scheduledStartTime || "" : "",
    title: video.snippet?.title || "",
    channelTitle: video.snippet?.channelTitle || "",
    channelId,
    channelThumbnailUrl: avatars.get(channelId) || "",
    thumbnailUrl: thumbnails.high?.url || thumbnails.medium?.url || thumbnails.default?.url || "",
    viewCount: video.statistics?.viewCount || "0",
    // Absent quand la chaîne masque les « J'aime » : chaîne vide, l'application n'affiche alors rien.
    likeCount: video.statistics?.likeCount || "",
    durationSeconds: String(parseYouTubeDuration(video.contentDetails?.duration || "")),
    publishedAt: video.snippet?.publishedAt || "",
  };
}

function upstreamError(status, data) {
  const reasons = (data?.error?.errors || []).map((entry) => entry.reason);
  if (reasons.includes("quotaExceeded") || reasons.includes("dailyLimitExceeded")) {
    return new ApiError(429, "quota_exceeded", "YouTube daily quota exceeded");
  }
  if (reasons.includes("rateLimitExceeded") || reasons.includes("userRateLimitExceeded")) {
    return new ApiError(429, "rate_limited", "YouTube rate limit reached");
  }
  // Aucune liste « populaires » pour cette catégorie : pas une panne (voir fetchPopular).
  if (reasons.includes("videoChartNotFound")) {
    return new ApiError(404, "chart_not_found", "No chart for this category");
  }
  // Liste de lecture supprimée, privée ou inexistante.
  if (["playlistNotFound", "playlistForbidden", "playlistItemsNotAccessible"].some((reason) => reasons.includes(reason))) {
    return new ApiError(404, "not_found", "Playlist not found");
  }
  // Jamais l'URL complète dans les journaux : elle contient la clé d'API.
  console.error("YouTube API error:", status, data?.error?.message || "Unknown error");
  return new ApiError(502, "upstream_error", "Unable to fetch YouTube videos");
}

async function youtubeApi(path, params, env) {
  if (!env.YOUTUBE_API_KEY) {
    throw new ApiError(500, "server_misconfigured", "YouTube API key is not configured");
  }

  const url = new URL(`https://www.googleapis.com/youtube/v3/${path}`);
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== "") {
      url.searchParams.set(key, String(value));
    }
  }
  url.searchParams.set("key", env.YOUTUBE_API_KEY);

  const response = await fetch(url.toString());
  let data = null;
  try {
    data = await response.json();
  } catch {
    data = null;
  }
  if (!response.ok || data === null) throw upstreamError(response.status, data);
  return data;
}

/** Photo de profil (https) d'une chaîne : la taille moyenne (240 px) suffit à un affichage net, sinon la plus proche. */
function channelAvatarUrl(channel) {
  const thumbnails = channel?.snippet?.thumbnails || {};
  const url = thumbnails.medium?.url || thumbnails.high?.url || thumbnails.default?.url || "";
  return typeof url === "string" && url.startsWith("https://") ? url : "";
}

/**
 * Photos de profil des chaînes d'une liste de vidéos : un seul appel « channels.list » (1 unité de quota)
 * pour au plus 50 chaînes. Jamais bloquant : sans photo, l'application affiche l'initiale de la chaîne.
 */
async function fetchChannelAvatars(channelIds, env) {
  const ids = [...new Set(channelIds.filter(Boolean))].slice(0, MAX_IDS);
  const avatars = new Map();
  if (ids.length === 0) return avatars;
  try {
    const data = await youtubeApi("channels", { part: "snippet", id: ids.join(","), maxResults: MAX_IDS }, env);
    for (const channel of data.items || []) {
      const url = channelAvatarUrl(channel);
      if (channel.id && url) avatars.set(channel.id, url);
    }
  } catch (error) {
    console.error("Channel avatars unavailable:", error?.message);
  }
  return avatars;
}

/** Vidéos au format de l'application, avec la photo de leur chaîne. */
async function mapVideos(videos, env) {
  const avatars = await fetchChannelAvatars(
    videos.map((video) => video.snippet?.channelId),
    env
  );
  return videos.map((video) => mapVideo(video, avatars));
}

/** Détails (durée, vues, direct…) de vidéos connues par leur identifiant, dans l'ordre demandé. */
async function fetchVideoDetails(ids, env) {
  if (ids.length === 0) return [];
  const details = await youtubeApi("videos", { part: VIDEO_PARTS, id: ids.join(",") }, env);
  const byId = new Map((details.items || []).map((video) => [video.id, video]));
  return mapVideos(ids.map((id) => byId.get(id)).filter(Boolean), env);
}

/** Liste de lecture au format de l'application. Sans « contentDetails » (détails indisponibles), le nombre de vidéos reste vide. */
function mapPlaylist(playlist) {
  const thumbnails = playlist.snippet?.thumbnails || {};
  const count = playlist.contentDetails?.itemCount;
  return {
    kind: "playlist",
    id: playlist.id || "",
    title: playlist.snippet?.title || "",
    channelTitle: playlist.snippet?.channelTitle || "",
    channelId: playlist.snippet?.channelId || "",
    thumbnailUrl: thumbnails.high?.url || thumbnails.medium?.url || thumbnails.default?.url || "",
    itemCount: count === undefined || count === null ? "" : String(count),
  };
}

/**
 * Listes de lecture trouvées par une recherche, avec leur nombre de vidéos : un seul appel « playlists.list »
 * (1 unité). Jamais bloquant : si l'appel échoue, on garde ce que la recherche a déjà donné (titre, miniature, chaîne).
 */
async function fetchPlaylistDetails(results, env) {
  const ids = [...new Set(results.map((result) => result.id))].slice(0, MAX_IDS);
  if (ids.length === 0) return [];
  let details = new Map();
  try {
    const data = await youtubeApi("playlists", { part: "snippet,contentDetails", id: ids.join(","), maxResults: MAX_IDS }, env);
    details = new Map((data.items || []).map((playlist) => [playlist.id, playlist]));
  } catch (error) {
    console.error("Playlist details unavailable:", error?.message);
  }
  return results
    .map((result) => mapPlaylist(details.get(result.id) || { id: result.id, snippet: result.snippet }))
    .filter((playlist) => playlist.id);
}

function readListParams(url, searchMode) {
  const query = (url.searchParams.get("q") || "").trim().slice(0, 200);
  const categoryId = url.searchParams.get("categoryId");
  const pageToken = url.searchParams.get("pageToken");
  const scope = url.searchParams.get("scope") || "videos";

  let regionCode = (url.searchParams.get("regionCode") || DEFAULT_REGION).toUpperCase();
  if (!REGION_CODE.test(regionCode)) regionCode = DEFAULT_REGION;

  if (searchMode && !query) throw new ApiError(400, "bad_request", "Search query is required");
  if (categoryId && !CATEGORY_ID.test(categoryId)) throw new ApiError(400, "bad_request", "Invalid categoryId");
  if (pageToken && !PAGE_TOKEN.test(pageToken)) throw new ApiError(400, "bad_request", "Invalid pageToken");
  if (searchMode && !Object.hasOwn(SEARCH_TYPES, scope)) throw new ApiError(400, "bad_request", "Invalid scope");

  return {
    query,
    // YouTube n'accepte la catégorie que pour une recherche de vidéos seules.
    categoryId: categoryId && !(searchMode && scope !== "videos") ? categoryId : undefined,
    pageToken: pageToken || undefined,
    regionCode,
    scope,
  };
}

// =====================================================
// ROUTES YOUTUBE
// =====================================================

function isLimitError(error) {
  return error instanceof ApiError && (error.code === "quota_exceeded" || error.code === "rate_limited");
}

/** Vidéos populaires, en un seul appel ; repli sur FALLBACK_REGION si le pays demandé n'a pas de liste. */
async function fetchPopular(params, regionCode, env) {
  const request = (region) =>
    youtubeApi(
      "videos",
      {
        part: VIDEO_PARTS,
        chart: "mostPopular",
        maxResults: MAX_RESULTS,
        pageToken: params.pageToken,
        videoCategoryId: params.categoryId,
        regionCode: region,
      },
      env
    );
  // « Pas de liste populaire pour cette catégorie » (certaines n'en ont pas) n'est pas une panne : liste vide,
  // gardée en cache comme les autres, au lieu d'une erreur que l'application réessaierait en vain.
  const requestOrEmpty = (region) =>
    request(region).catch((error) => {
      if (error instanceof ApiError && error.code === "chart_not_found") return { items: [] };
      throw error;
    });

  try {
    const data = await requestOrEmpty(regionCode);
    if ((data.items || []).length > 0 || regionCode === FALLBACK_REGION) return data;
  } catch (error) {
    // Quota épuisé : inutile de réessayer avec une autre région.
    if (isLimitError(error) || regionCode === FALLBACK_REGION) throw error;
  }
  return requestOrEmpty(FALLBACK_REGION);
}

async function getFeed(url, env) {
  const params = readListParams(url, false);
  const popular = await fetchPopular(params, params.regionCode, env);
  const items = await mapVideos((popular.items || []).filter((video) => video.id), env);
  return publicJson(JSON.stringify({ items, nextPageToken: popular.nextPageToken || null }));
}

/** Recherche : vidéos, listes de lecture ou les deux, dans l'ordre choisi par YouTube. */
async function loadSearch(params, env) {
  const searchData = await youtubeApi(
    "search",
    {
      part: "snippet",
      maxResults: MAX_RESULTS,
      pageToken: params.pageToken,
      regionCode: params.regionCode,
      q: params.query,
      type: SEARCH_TYPES[params.scope],
      videoCategoryId: params.categoryId,
    },
    env
  );
  return { items: await detailedResults(searchData.items || [], env), nextPageToken: searchData.nextPageToken || null };
}

/** Résultats bruts d'une recherche → vidéos (durée, vues, direct…) et listes de lecture (nombre de vidéos), même ordre. */
async function detailedResults(searchItems, env) {
  const results = [];
  for (const item of searchItems) {
    if (item.id?.videoId) results.push({ kind: "video", id: item.id.videoId });
    else if (item.id?.playlistId) results.push({ kind: "playlist", id: item.id.playlistId, snippet: item.snippet });
  }
  const [videos, playlists] = await Promise.all([
    fetchVideoDetails(results.filter((result) => result.kind === "video").map((result) => result.id), env),
    fetchPlaylistDetails(results.filter((result) => result.kind === "playlist"), env),
  ]);
  const byId = new Map([...videos, ...playlists].map((entry) => [entry.id, entry]));
  return results.map((result) => byId.get(result.id)).filter(Boolean);
}

/** Directs en cours, les plus regardés d'abord (« search.list » avec eventType=live : 100 unités, d'où le cache d'une heure). */
async function loadLive(params, env) {
  const searchData = await youtubeApi(
    "search",
    {
      part: "snippet",
      maxResults: MAX_RESULTS,
      pageToken: params.pageToken,
      regionCode: params.regionCode,
      type: "video",
      eventType: "live",
      order: "viewCount",
    },
    env
  );
  return { items: await detailedResults(searchData.items || [], env), nextPageToken: searchData.nextPageToken || null };
}

/** Une page d'une liste de lecture : ses vidéos (au format de l'application) et, à la première page, ses informations. */
async function getPlaylist(url, env) {
  const playlistId = url.searchParams.get("id") || "";
  const pageToken = url.searchParams.get("pageToken");
  if (!PLAYLIST_ID.test(playlistId)) throw new ApiError(400, "bad_request", "Invalid playlist id");
  if (pageToken && !PAGE_TOKEN.test(pageToken)) throw new ApiError(400, "bad_request", "Invalid pageToken");

  const [page, playlist] = await Promise.all([
    youtubeApi(
      "playlistItems",
      { part: "contentDetails", playlistId, maxResults: PLAYLIST_PAGE_SIZE, pageToken: pageToken || undefined },
      env
    ),
    pageToken ? Promise.resolve(null) : fetchPlaylistInfo(playlistId, env),
  ]);
  const ids = [
    ...new Set(
      (page.items || []).map((item) => item.contentDetails?.videoId).filter((videoId) => typeof videoId === "string" && VIDEO_ID.test(videoId))
    ),
  ];
  const items = await fetchVideoDetails(ids, env);
  return publicJson(JSON.stringify({ playlist, items, nextPageToken: page.nextPageToken || null }));
}

/** Titre, chaîne et nombre de vidéos d'une liste ; null si YouTube ne les donne pas (la liste reste lisible). */
async function fetchPlaylistInfo(playlistId, env) {
  try {
    const data = await youtubeApi("playlists", { part: "snippet,contentDetails", id: playlistId }, env);
    const playlist = (data.items || [])[0];
    return playlist ? mapPlaylist(playlist) : null;
  } catch (error) {
    console.error("Playlist info unavailable:", error?.message);
    return null;
  }
}

async function getVideosByIds(url, env) {
  const ids = [...new Set((url.searchParams.get("ids") || "").split(",").map((id) => id.trim()).filter(Boolean))];
  if (ids.length === 0 || ids.length > MAX_IDS || !ids.every((id) => VIDEO_ID.test(id))) {
    throw new ApiError(400, "bad_request", "ids must contain 1 to 50 valid video identifiers");
  }
  return publicJson(JSON.stringify({ items: await fetchVideoDetails(ids, env), nextPageToken: null }));
}

// =====================================================
// RECHERCHE : CACHE ET PLAFOND JOURNALIER (D1)
// =====================================================

const schemaReady = new WeakMap();

function ensureSchema(db) {
  let ready = schemaReady.get(db);
  if (!ready) {
    ready = db
      .batch([
        db.prepare(
          "CREATE TABLE IF NOT EXISTS search_cache (cache_key TEXT PRIMARY KEY, body TEXT NOT NULL, expires_at INTEGER NOT NULL)"
        ),
        db.prepare("CREATE TABLE IF NOT EXISTS api_usage (day TEXT PRIMARY KEY, searches INTEGER NOT NULL)"),
      ])
      .catch((error) => {
        schemaReady.delete(db);
        throw error;
      });
    schemaReady.set(db, ready);
  }
  return ready;
}

const nowSeconds = () => Math.floor(Date.now() / 1000);

/** Jour du quota YouTube : il se renouvelle à minuit, heure du Pacifique. */
export function quotaDay(timestampMs = Date.now()) {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Los_Angeles",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(timestampMs);
}

function searchDailyCap(env) {
  const value = Number.parseInt(env.SEARCH_DAILY_CAP, 10);
  return Number.isFinite(value) && value > 0 ? value : DEFAULT_SEARCH_DAILY_CAP;
}

async function readCachedSearch(db, key) {
  const row = await db
    .prepare("SELECT body FROM search_cache WHERE cache_key = ? AND expires_at > ?")
    .bind(key, nowSeconds())
    .first();
  return row?.body || null;
}

/** Compte une recherche dans le plafond du jour et renvoie le total, celle-ci comprise. */
async function reserveSearch(db) {
  const row = await db
    .prepare(
      "INSERT INTO api_usage (day, searches) VALUES (?, 1) ON CONFLICT(day) DO UPDATE SET searches = searches + 1 RETURNING searches"
    )
    .bind(quotaDay())
    .first();
  return Number(row?.searches ?? 1);
}

async function storeSearch(db, key, body, ttlSeconds) {
  const now = nowSeconds();
  await db.batch([
    db
      .prepare("INSERT OR REPLACE INTO search_cache (cache_key, body, expires_at) VALUES (?, ?, ?)")
      .bind(key, body, now + ttlSeconds),
    db.prepare("DELETE FROM search_cache WHERE expires_at <= ?").bind(now),
    db.prepare("DELETE FROM api_usage WHERE day < ?").bind(quotaDay(Date.now() - USAGE_RETENTION_DAYS * 86_400_000)),
  ]);
}

/**
 * Toute opération qui coûte une recherche YouTube (100 unités) : lecture dans la base D1, sinon comptage dans le plafond
 * du jour, appel à YouTube, puis mise en cache pendant ttlSeconds.
 */
async function cachedSearch(env, ctx, cacheKey, ttlSeconds, load) {
  const db = env.NOVASTREAM_DB;

  if (db) {
    try {
      await ensureSchema(db);
      const cached = await readCachedSearch(db, cacheKey);
      if (cached) return publicJson(cached);

      const used = await reserveSearch(db);
      if (used > searchDailyCap(env)) {
        throw new ApiError(429, "quota_exceeded", "Daily search limit reached");
      }
    } catch (error) {
      if (error instanceof ApiError) throw error;
      // Base indisponible : on continue sans cache ni plafond (YouTube refusera lui-même si le quota est épuisé).
      console.error("D1 unavailable, continuing without search cache:", error?.message);
    }
  }

  const result = await load();
  const text = JSON.stringify(result);
  if (db && result.items.length > 0) {
    ctx?.waitUntil(
      storeSearch(db, cacheKey, text, ttlSeconds).catch((error) => console.error("Search cache write failed:", error?.message))
    );
  }
  return publicJson(text);
}

async function getSearch(url, env, ctx) {
  const params = readListParams(url, true);
  // La clé d'une recherche de vidéos seules ne change pas ; les autres portées ont leur propre entrée.
  const kind = params.scope === "videos" ? "search" : `search-${params.scope}`;
  const cacheKey = [kind, params.regionCode, params.categoryId || "", params.pageToken || "", params.query.toLowerCase()].join("|");
  return cachedSearch(env, ctx, cacheKey, SEARCH_CACHE_SECONDS, () => loadSearch(params, env));
}

async function getLive(url, env, ctx) {
  const params = readListParams(url, false);
  const cacheKey = ["live", params.regionCode, params.pageToken || ""].join("|");
  return cachedSearch(env, ctx, cacheKey, LIVE_CACHE_SECONDS, () => loadLive(params, env));
}

// =====================================================
// PROTECTION CONTRE LES ABUS
// =====================================================

async function checkRateLimit(request, env) {
  if (!env.RATE_LIMITER) return; // liaison facultative : voir wrangler.toml
  const key = request.headers.get("CF-Connecting-IP") || "unknown";
  let allowed = true;
  try {
    ({ success: allowed } = await env.RATE_LIMITER.limit({ key }));
  } catch (error) {
    console.error("Rate limiter unavailable:", error?.message);
    return;
  }
  if (!allowed) throw new ApiError(429, "rate_limited", "Too many requests", { "Retry-After": "60" });
}

// =====================================================
// ROUTEUR
// =====================================================

const API_ROUTES = new Map([
  ["/api/youtube/feed", (url, env) => getFeed(url, env)],
  ["/api/youtube/search", (url, env, ctx) => getSearch(url, env, ctx)],
  ["/api/youtube/videos", (url, env) => getVideosByIds(url, env)],
  ["/api/youtube/playlist", (url, env) => getPlaylist(url, env)],
  ["/api/youtube/live", (url, env, ctx) => getLive(url, env, ctx)],
]);

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);

    try {
      if (request.method !== "GET") {
        return json({ error: "Method not allowed", code: "method_not_allowed" }, 405, { Allow: "GET" });
      }

      if (url.pathname === "/") return json({ service: "NovaStream API", status: "online" });

      if (url.pathname === "/privacy") {
        return new Response(renderPrivacyPage(env.CONTACT_EMAIL), {
          headers: {
            "Content-Type": "text/html; charset=utf-8",
            "Cache-Control": "public, max-age=3600",
            "X-Content-Type-Options": "nosniff",
          },
        });
      }

      // Anciennes versions de l'application : la connexion Google n'existe plus.
      if (url.pathname.startsWith("/oauth/")) {
        return json({ error: "Google sign-in was removed from NovaStream", code: "gone" }, 410);
      }

      const handler = API_ROUTES.get(url.pathname);
      if (!handler) return json({ error: "Not found", code: "not_found" }, 404);

      await checkRateLimit(request, env);

      // Cache Cloudflare : une même page n'est demandée qu'une fois à YouTube pendant FEED_CACHE_SECONDS.
      const edgeCache = globalThis.caches?.default;
      const cached = edgeCache ? await edgeCache.match(request) : undefined;
      if (cached) return cached;

      const response = await handler(url, env, ctx);
      if (response.status === 200 && edgeCache) ctx?.waitUntil(edgeCache.put(request, response.clone()));
      return response;
    } catch (error) {
      return errorResponse(error);
    }
  },
};
