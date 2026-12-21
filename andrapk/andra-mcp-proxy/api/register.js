import { Redis } from "@upstash/redis";

const redis = Redis.fromEnv();
const DEFAULT_KEY = "andra:upstream:default";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  const secret = req.headers["x-sync-secret"] || "";
  if (!process.env.SYNC_SECRET || secret !== process.env.SYNC_SECRET) {
    return res.status(401).json({ error: "Unauthorized: invalid X-Sync-Secret" });
  }

  const { tunnelUrl, deviceId } = req.body || {};
  if (!tunnelUrl || typeof tunnelUrl !== "string") {
    return res.status(400).json({ error: "Missing tunnelUrl" });
  }

  let parsed;
  try {
    parsed = new URL(tunnelUrl);
  } catch {
    return res.status(400).json({ error: "Invalid tunnelUrl format" });
  }

  if (parsed.protocol !== "https:") {
    return res.status(400).json({ error: "tunnelUrl must use https://" });
  }

  const cleanOrigin = parsed.origin;
  const safeDevice = deviceId
    ? String(deviceId).replace(/[^a-zA-Z0-9_-]/g, "")
    : "";
  const key = safeDevice && safeDevice !== "default"
    ? `andra:upstream:${safeDevice}`
    : DEFAULT_KEY;

  const updatedAt = new Date().toISOString();
  await redis.set(key, {
    upstream: cleanOrigin,
    updatedAt,
  });

  return res.status(200).json({
    ok: true,
    key,
    upstream: cleanOrigin,
    updatedAt,
  });
}
