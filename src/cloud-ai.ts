const SUPABASE_URL = "https://iuozfclcuzaurxghmfoc.supabase.co";
const SUPABASE_PUBLISHABLE_KEY = "sb_publishable_mrt4Eax28ml4T6ltcugaLA_uBESTNiT";
const SESSION_KEY = "mivqo-ai-anon-session-v1";

type Session = { access_token: string; refresh_token: string; expires_at?: number; expires_in?: number };
type Turn = { role: "user" | "assistant"; content: string };

async function authRequest(path: string, body: unknown) {
  const response = await fetch(SUPABASE_URL + "/auth/v1/" + path, {
    method: "POST",
    headers: { "Content-Type": "application/json", apikey: SUPABASE_PUBLISHABLE_KEY },
    body: JSON.stringify(body),
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message = typeof data.msg === "string" ? data.msg : typeof data.message === "string" ? data.message : typeof data.error_description === "string" ? data.error_description : "Supabase anonymous sign-in failed.";
    throw new Error(message);
  }
  return data as Session;
}

function saveSession(session: Session) {
  if (!session.access_token || !session.refresh_token) throw new Error("Supabase returned an incomplete sign-in session.");
  const expiresAt = session.expires_at ?? Math.floor(Date.now() / 1000) + (session.expires_in ?? 3600);
  const stored = { ...session, expires_at: expiresAt };
  localStorage.setItem(SESSION_KEY, JSON.stringify(stored));
  return stored;
}

async function getSession(): Promise<Session> {
  let session: Session | null = null;
  try { session = JSON.parse(localStorage.getItem(SESSION_KEY) || "null") as Session | null; } catch { session = null; }
  if (session?.access_token && session.expires_at && session.expires_at > Math.floor(Date.now() / 1000) + 60) return session;
  if (session?.refresh_token) {
    try { return saveSession(await authRequest("token?grant_type=refresh_token", { refresh_token: session.refresh_token })); }
    catch { localStorage.removeItem(SESSION_KEY); }
  }
  return saveSession(await authRequest("signup", { data: {} }));
}

function extractText(event: any): string {
  const parts = event?.candidates?.[0]?.content?.parts;
  return Array.isArray(parts) ? parts.map((part: any) => typeof part?.text === "string" ? part.text : "").join("") : "";
}

export class CloudAI {
  static async generate(message: string, history: Turn[], context = ""): Promise<string> {
    const session = await getSession();
    const response = await fetch(SUPABASE_URL + "/functions/v1/mivqo-chat", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        apikey: SUPABASE_PUBLISHABLE_KEY,
        Authorization: "Bearer " + session.access_token,
      },
      body: JSON.stringify({ message, history: history.slice(-8), context }),
    });
    if (!response.ok) {
      const data = await response.json().catch(() => ({}));
      throw new Error(typeof data.error === "string" ? data.error : typeof data.message === "string" ? data.message : "Cloud AI request failed (" + response.status + ").");
    }
    if (!response.body) throw new Error("Gemini stream is unavailable.");
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = "";
    let answer = "";
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const events = buffer.split("\n\n");
      buffer = events.pop() ?? "";
      for (const eventText of events) {
        for (const line of eventText.split("\n")) {
          if (!line.startsWith("data:")) continue;
          const raw = line.slice(5).trim();
          if (!raw || raw === "[DONE]") continue;
          try { answer += extractText(JSON.parse(raw)); } catch { /* Ignore incomplete SSE frames. */ }
        }
      }
    }
    buffer += decoder.decode();
    if (buffer.trim()) {
      for (const line of buffer.split("\n")) {
        if (line.startsWith("data:")) {
          const raw = line.slice(5).trim();
          if (raw && raw !== "[DONE]") {
            try { answer += extractText(JSON.parse(raw)); } catch { /* Ignore final non-JSON frame. */ }
          }
        }
      }
    }
    return answer.trim();
  }
}
