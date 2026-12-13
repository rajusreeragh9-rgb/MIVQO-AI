/**
 * Local conversational retrieval engine.
 * Adapted from the TF-IDF / cosine-similarity / fuzzy-match approach described by
 * XIZOAHUB's SmartLearn Browser (MIT): https://github.com/XIZOAHUB/smartlearn-browser
 * This integration is independently implemented for JARVIS and stores no external data.
 */
type Turn = { role: "user" | "assistant"; content: string };

const STOP = new Set([
  "the","a","an","is","are","was","were","am","i","you","your","my","me","to","of","for","in","on","at","and","or","it","this","that","what","how","why","when","where","who","do","does","did","can","could","would","should",
  "എന്ത്","എന്താണ്","എന്താ","ആണ്","ആയി","എനിക്ക്","നിനക്ക്","എന്റെ","നിന്റെ","ഒരു","ഇത്","അത്","എങ്ങനെ","ആരാണ്","എവിടെ","എപ്പോൾ","എന്തുകൊണ്ട്"
]);

function normalize(text: string): string {
  return text.normalize("NFC").toLocaleLowerCase("en-IN")
    .replace(/[’']/g, "").replace(/[^\p{L}\p{N}\s]/gu, " ")
    .replace(/\s+/g, " ").trim();
}
function tokens(text: string): string[] {
  return normalize(text).split(" ").filter(word => word.length > 1 && !STOP.has(word));
}
function vector(text: string, docs: string[][]): Map<string, number> {
  const words = tokens(text);
  const counts = new Map<string, number>();
  for (const word of words) counts.set(word, (counts.get(word) || 0) + 1);
  const result = new Map<string, number>();
  for (const [word, count] of counts) {
    const df = docs.reduce((n, doc) => n + (doc.includes(word) ? 1 : 0), 0);
    const idf = Math.log(1 + (docs.length + 1) / (df + 1)) + 1;
    result.set(word, (count / Math.max(words.length, 1)) * idf);
  }
  return result;
}
function cosine(a: Map<string, number>, b: Map<string, number>): number {
  let dot = 0, aa = 0, bb = 0;
  for (const v of a.values()) aa += v * v;
  for (const v of b.values()) bb += v * v;
  for (const [word, value] of a) dot += value * (b.get(word) || 0);
  return aa && bb ? dot / (Math.sqrt(aa) * Math.sqrt(bb)) : 0;
}
function editDistance(a: string, b: string): number {
  if (a === b) return 0;
  if (!a.length) return b.length;
  if (!b.length) return a.length;
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) {
    const next = [i];
    for (let j = 1; j <= b.length; j++) {
      next[j] = Math.min(next[j - 1] + 1, prev[j] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    }
    prev = next;
  }
  return prev[b.length];
}
function fuzzyOverlap(a: string[], b: string[]): number {
  if (!a.length || !b.length) return 0;
  let hits = 0;
  for (const word of a) {
    if (b.includes(word)) { hits++; continue; }
    if (word.length < 4) continue;
    if (b.some(other => other.length >= 4 && editDistance(word, other) <= (word.length >= 7 ? 2 : 1))) hits++;
  }
  return hits / Math.max(a.length, b.length);
}
const BAD_ANSWERS = [
  "ഈ ചോദ്യം മനസ്സിലാക്കാൻ", "വ്യക്തമായ വിവരം ഇപ്പോഴത്തെ local engine",
  "കുറച്ച് കൂടി വിശദമായി ചോദിക്കാമോ", "തെറ്റായ മറുപടി ഉണ്ടാക്കില്ല"
];

/** Reuses a prior answer only when the new question is genuinely similar. */
export function retrieveLearnedAnswer(question: string, history: Turn[]): string | null {
  const queryTokens = tokens(question);
  if (queryTokens.length < 2) return null;
  const pairs: { question: string; answer: string; tokens: string[]; index: number }[] = [];
  for (let i = 0; i < history.length - 1; i++) {
    const user = history[i], assistant = history[i + 1];
    if (user.role !== "user" || assistant.role !== "assistant") continue;
    const answer = assistant.content.trim();
    if (!answer || BAD_ANSWERS.some(part => answer.toLocaleLowerCase("en").includes(part.toLocaleLowerCase("en")))) continue;
    const oldTokens = tokens(user.content);
    if (oldTokens.length < 2) continue;
    pairs.push({ question: user.content, answer, tokens: oldTokens, index: i });
  }
  if (!pairs.length) return null;
  const docs = [...pairs.map(pair => pair.tokens), queryTokens];
  const queryVector = vector(question, docs);
  let best: { answer: string; score: number; index: number } | null = null;
  for (const pair of pairs) {
    const tfidf = cosine(queryVector, vector(pair.question, docs));
    const fuzzy = fuzzyOverlap(queryTokens, pair.tokens);
    const score = tfidf * 0.72 + fuzzy * 0.28;
    if (!best || score > best.score || (score === best.score && pair.index > best.index))
      best = { answer: pair.answer, score, index: pair.index };
  }
  // Conservative threshold avoids answering unrelated questions with stale replies.
  return best && best.score >= 0.68 ? best.answer : null;
}
