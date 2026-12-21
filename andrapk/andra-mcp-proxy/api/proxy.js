import { Redis } from "@upstash/redis";

const redis = Redis.fromEnv();
const DEFAULT_KEY = "andra:upstream:default";

const HOP_BY_HOP_HEADERS = new Set([
  "connection",
  "keep-alive",
  "proxy-authenticate",
  "proxy-authorization",
  "te",
  "trailers",
  "transfer-encoding",
  "upgrade",
  "host",
  "content-length",
]);

function readRawBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on("data", (chunk) => chunks.push(chunk));
    req.on("end", () => resolve(Buffer.concat(chunks)));
    req.on("error", reject);
  });
}

export default async function handler(req, res) {
  const hostHeader = req.headers["x-forwarded-host"] || req.headers.host || "";
  const forwardedHost = String(hostHeader).split(",")[0].trim();
  const urlObj = new URL(req.url, `https://${forwardedHost || "localhost"}`);
  const targetPath = urlObj.searchParams.get("__path") || "/";
  urlObj.searchParams.delete("__path");
  const qs = urlObj.searchParams.toString();

  if (targetPath === "/health" || targetPath === "/api/health") {
    const rec = await redis.get(DEFAULT_KEY);
    return res.status(200).json({
      ok: true,
      hasUpstream: Boolean(rec?.upstream),
      updatedAt: rec?.updatedAt || null,
    });
  }

  const record = await redis.get(DEFAULT_KEY);
  const upstreamOrigin = record?.upstream;

  if (!upstreamOrigin) {
    return res.status(503).json({
      error: "tunnel_offline",
      message: "Tunnel HP belum aktif. Tekan 'Start Tunnel' di Andra Control.",
    });
  }

  const targetUrl = `${upstreamOrigin}${targetPath}${qs ? `?${qs}` : ""}`;
  const publicOrigin = `https://${forwardedHost}`;

  const forwardHeaders = new Headers();
  for (const [k, v] of Object.entries(req.headers)) {
    if (!v || HOP_BY_HOP_HEADERS.has(k.toLowerCase())) continue;
    forwardHeaders.set(k, Array.isArray(v) ? v.join(", ") : String(v));
  }
  if (forwardedHost) {
    forwardHeaders.set("x-forwarded-host", forwardedHost);
  }
  forwardHeaders.set("x-forwarded-proto", "https");

  const method = req.method || "GET";
  const hasBody = method !== "GET" && method !== "HEAD";
  const body = hasBody ? await readRawBody(req) : undefined;

  let upstreamRes;
  try {
    upstreamRes = await fetch(targetUrl, {
      method,
      headers: forwardHeaders,
      body,
      redirect: "manual",
    });
  } catch (err) {
    return res.status(502).json({
      error: "upstream_unreachable",
      message: "Tunnel HP tidak merespons. Pastikan Andra Control & cloudflared aktif.",
      detail: String(err?.message || err),
    });
  }

  res.status(upstreamRes.status);
  upstreamRes.headers.forEach((value, key) => {
    const lower = key.toLowerCase();
    if (HOP_BY_HOP_HEADERS.has(lower) || lower === "content-encoding") return;
    if (lower === "location" && value.startsWith(upstreamOrigin)) {
      res.setHeader(key, value.replace(upstreamOrigin, publicOrigin));
      return;
    }
    res.setHeader(key, value);
  });

  const contentType = (upstreamRes.headers.get("content-type") || "").toLowerCase();
  const isOAuthMetadata =
    targetPath.startsWith("/.well-known/") ||
    targetPath.includes("oauth-authorization-server") ||
    targetPath.includes("oauth-protected-resource");

  if (isOAuthMetadata && contentType.includes("application/json")) {
    const rawText = await upstreamRes.text();
    const rewritten = rawText.replaceAll(upstreamOrigin, publicOrigin);
    res.setHeader("content-type", "application/json; charset=utf-8");
    return res.send(rewritten);
  }

  const buf = Buffer.from(await upstreamRes.arrayBuffer());
  return res.send(buf);
}
