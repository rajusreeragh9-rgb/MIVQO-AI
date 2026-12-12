const SUPABASE_URL = import.meta.env.VITE_SUPABASE_URL || "https://iuozfclcuzaurxghmfoc.supabase.co";
const SUPABASE_KEY = import.meta.env.VITE_SUPABASE_ANON_KEY || "sb_publishable_mrt4Eax28ml4T6ltcugaLA_uBESTNiT";
const SESSION_KEY = "jarvis-anon-session-v1";

type Session = { access_token: string; refresh_token: string; expires_at?: number; expires_in?: number };
type ChatMessage = { role: "user" | "assistant"; content: string };

async function authRequest(path: string, body: unknown): Promise<any> {
  const response = await fetch(SUPABASE_URL + path, {
    method: "POST",
    headers: { "Content-Type": "application/json", apikey: SUPABASE_KEY },
    body: JSON.stringify(body),
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.msg || data.message || data.error_description || data.error || "Anonymous sign-in failed.");
  return data;
}

async function getSession(): Promise<Session> {
  let session: Session | null = null;
  try { session = JSON.parse(localStorage.getItem(SESSION_KEY) || "null"); } catch {}
  if (session?.access_token && session.refresh_token) {
    if (!session.expires_at || session.expires_at * 1000 > Date.now() + 60_000) return session;
    const refreshed = await authRequest("/auth/v1/token?grant_type=refresh_token", { refresh_token: session.refresh_token });
    const next = { ...refreshed, expires_at: Math.floor(Date.now() / 1000) + (refreshed.expires_in || 3600) };
    localStorage.setItem(SESSION_KEY, JSON.stringify(next));
    return next;
  }
  const created = await authRequest("/auth/v1/signup", { data: {} });
  if (!created.access_token || !created.refresh_token) {
    throw new Error("Supabase Anonymous Sign-ins പ്രവർത്തനക്ഷമമല്ല. Supabase Auth settings-ൽ Anonymous Sign-ins enable ചെയ്യണം.");
  }
  const next = { ...created, expires_at: Math.floor(Date.now() / 1000) + (created.expires_in || 3600) };
  localStorage.setItem(SESSION_KEY, JSON.stringify(next));
  return next;
}

function extractText(chunk: any): string {
  return (chunk?.candidates?.[0]?.content?.parts || [])
    .map((part: any) => typeof part.text === "string" ? part.text : "")
    .join("");
}

export async function askOnlineAI(message: string, history: ChatMessage[]): Promise<string> {
  if (!navigator.onLine) throw new Error("ഇന്റർനെറ്റ് കണക്ഷൻ ലഭ്യമല്ല.");
  const session = await getSession();
  const response = await fetch(SUPABASE_URL + "/functions/v1/mivqo-chat", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      apikey: SUPABASE_KEY,
      Authorization: "Bearer " + session.access_token,
    },
    body: JSON.stringify({ message, history: history.slice(-8) }),
  });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.error || data.message || "Online AI ഇപ്പോൾ മറുപടി നൽകുന്നില്ല.");
  }
  if (!response.body) throw new Error("AI stream ലഭിച്ചില്ല.");
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let answer = "";
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split("\n");
    buffer = lines.pop() || "";
    for (const line of lines) {
      if (!line.startsWith("data:")) continue;
      const raw = line.slice(5).trim();
      if (!raw || raw === "[DONE]") continue;
      try { answer += extractText(JSON.parse(raw)); } catch {}
    }
  }
  if (!answer.trim()) throw new Error("AI-യിൽ നിന്ന് വായിക്കാവുന്ന മറുപടി ലഭിച്ചില്ല.");
  return answer.trim();
}
