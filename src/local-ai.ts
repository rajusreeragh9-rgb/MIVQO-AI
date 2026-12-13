export type PersonalLearning = {
  messagesSeen: number; typedMessages: number; voiceMessages: number;
  malayalamMessages: number; manglishMessages: number; englishMessages: number;
  averageWords: number; preferredReply: "short" | "detailed" | "unknown";
  examples: string[]; learnedAt: string;
};
export type PersonalData = {
  profile: { name: string; style: string; budget: string; notes: string };
  memories: string[];
  reminders: { title: string; when: string; done: boolean }[];
  debts: { person: string; kind: "they_owe" | "i_owe"; amount: number; paid: number }[];
  entries: { kind: "income" | "expense" | "saving"; title: string; amount: number }[];
  learning?: PersonalLearning;
};
export const emptyLearning = (): PersonalLearning => ({
  messagesSeen: 0, typedMessages: 0, voiceMessages: 0,
  malayalamMessages: 0, manglishMessages: 0, englishMessages: 0,
  averageWords: 0, preferredReply: "unknown", examples: [], learnedAt: ""
});
const words = (s: string) => s.trim().split(/\s+/u).filter(Boolean).length;
const hasMalayalam = (s: string) => /[\u0D00-\u0D7F]/u.test(s);
const hasLatin = (s: string) => /[a-z]/i.test(s);

// Normalize common spelling variations without changing the user's stored/display text.
export function normalizeMessage(input: string): string {
  return input.normalize("NFC").toLocaleLowerCase("en-IN")
    .replace(/[’']/g, "'").replace(/[?.,!،؛:]+/g, " ")
    .replace(/\s+/g, " ").trim();
}
const has = (q: string, patterns: RegExp[]) => patterns.some(p => p.test(q));
const manglishAliases: Record<string, string> = {
  entte: "ente", entey: "ente", enre: "ente", entee: "ente",
  peeru: "peru", per: "peru", njn: "njan", njaan: "njan",
  ninakk: "ninakku", ninkk: "ninakku", ninaku: "ninakku",
  enthoke: "enthokke", enthokey: "enthokke", patum: "pattum",
  aaraan: "aara", aaranu: "aara", paray: "parayu",
  para: "parayu", pari: "parayu", sheri: "seri", sherii: "seri", ethra: "ethra",
  ooho: "oho", ohho: "oho", aaha: "aha"
};
export function canonicalizeMessage(input: string): string {
  return normalizeMessage(input).split(" ").map(word => manglishAliases[word] || word).join(" ");
}
const invalidNameWords = /^(?:para|parayu|paray|paranju|tell|say|please|entha|enthaa|etha|ethaa|what|is|aara|aaranu|who|fine|good|okay|ok|thanks|thank|hello|hi|sukham|പറ|പറയൂ|പറയുക|എന്താ|എന്താണ്|ആരാണ്)$/i;
export function isValidName(value: string): boolean {
  const name = value.trim().replace(/\s+/g, " ");
  return !!name && name.length <= 40 && !name.split(" ").some(part => invalidNameWords.test(part)) &&
    /^[\p{L}][\p{L}'-]*(?:\s+[\p{L}][\p{L}'-]*){0,2}$/u.test(name);
}
export function learnFromMessage(text: string, mode: "typed" | "voice", previous?: PersonalLearning): PersonalLearning {
  const p = { ...emptyLearning(), ...(previous || {}) };
  const n = p.messagesSeen + 1, count = words(text);
  const ml = hasMalayalam(text), latin = hasLatin(text);
  return {
    ...p, messagesSeen: n,
    typedMessages: p.typedMessages + (mode === "typed" ? 1 : 0),
    voiceMessages: p.voiceMessages + (mode === "voice" ? 1 : 0),
    malayalamMessages: p.malayalamMessages + (ml && !latin ? 1 : 0),
    manglishMessages: p.manglishMessages + (ml && latin ? 1 : 0),
    englishMessages: p.englishMessages + (!ml && latin ? 1 : 0),
    averageWords: Math.round(((p.averageWords * p.messagesSeen) + count) / n),
    preferredReply: /ചുരുക്കി|short ആയി|brief ആയി/i.test(text) ? "short" :
      /വിശദമായി|detail ആയി|step by step|വിശദീകരി/i.test(text) ? "detailed" : p.preferredReply,
    examples: [...p.examples, text.slice(0, 240)].slice(-20),
    learnedAt: new Date().toISOString()
  };
}
export function extractUserName(message: string): string | null {
  const value = canonicalizeMessage(message).replace(/[.!?,،؛:]+$/g, "").trim();
  const match = value.match(/^(?:(?:ente|എന്റെ)\s+(?:peru|പേര്)|my\s+name\s+is|i\s+am|i'm|njan|ഞാൻ)\s+(.+)$/i);
  if (!match) return null;
  let candidate = match[1].trim().replace(/\s+/g, " ");
  candidate = candidate.replace(/\s+(?:aanu|aane|ennanu|ennu|ആണ്|എന്നാണ്|എന്നാ)$/i, "").trim();
  if (!isValidName(candidate)) return null;
  return candidate.split(" ").map(part => part.charAt(0).toLocaleUpperCase("en-US") + part.slice(1)).join(" ");
}
const money = (n: number) => "₹" + n.toLocaleString("en-IN", { maximumFractionDigits: 2 });

// A safe arithmetic parser: no eval(), network, or arbitrary code execution.
function calculate(text: string): number | null {
  const candidate = text.replace(/,/g, "").replace(/×/g, "*").replace(/÷/g, "/")
    .replace(/\bplus\b/gi, "+").replace(/\bminus\b/gi, "-")
    .replace(/\binto\b/gi, "*").replace(/\btimes\b/gi, "*")
    .replace(/\bdivided by\b/gi, "/").replace(/\bmultiplied by\b/gi, "*")
    .replace(/\bwhat is\b|\bcalculate\b|\bsolve\b|\banswer\b/gi, "")
    .replace(/[?=₹]/g, " ").trim();
  if (!candidate || !/^[\d\s()+\-*/%.]+$/.test(candidate) || !/\d/.test(candidate)) return null;
  const tokens = candidate.match(/\d+(?:\.\d+)?|[()+\-*/%]/g) || [];
  if (tokens.join("") !== candidate.replace(/\s/g, "")) return null;
  let pos = 0;
  const factor = (): number => {
    const t = tokens[pos++];
    if (t === "+" || t === "-") { const v = factor(); return t === "-" ? -v : v; }
    if (t === "(") { const v = expr(); if (tokens[pos++] !== ")") throw Error("paren"); return v; }
    const n = Number(t); if (!Number.isFinite(n)) throw Error("number"); return n;
  };
  const term = (): number => {
    let v = factor();
    while (["*", "/", "%"].includes(tokens[pos])) {
      const op = tokens[pos++], b = factor();
      if ((op === "/" || op === "%") && b === 0) throw Error("zero");
      v = op === "*" ? v * b : op === "/" ? v / b : v % b;
    }
    return v;
  };
  const expr = (): number => {
    let v = term();
    while (tokens[pos] === "+" || tokens[pos] === "-") {
      const op = tokens[pos++], b = term(); v = op === "+" ? v + b : v - b;
    }
    return v;
  };
  try { const result = expr(); return pos === tokens.length && Number.isFinite(result) ? result : null; }
  catch { return null; }
}
export function personalReply(question: string, data: PersonalData, history: { role: "user" | "assistant"; content: string }[] = []): string {
  const q = canonicalizeMessage(question);
  const l = { ...emptyLearning(), ...(data.learning || {}) };
  const savedName = isValidName(data.profile.name || "") ? data.profile.name.trim() : "";
  const previousAssistant = [...history].reverse().find(x => x.role === "assistant")?.content || "";
  const previousUser = [...history].reverse().find(x => x.role === "user" && x.content !== question)?.content || "";
  const matches = (...patterns: RegExp[]) => patterns.some(pattern => pattern.test(q));

  if (matches(/^(?:ninte|ninakku|ningalude) peru (?:entha|enthaa|etha|ethaa)$/,
    /^(?:what is|whats) your name$/, /^(?:nee|ni) aara$/, /^(?:who are you)$/))
    return "എന്റെ പേര് JARVIS എന്നാണ്. ഞാൻ ഈ വെബ്സൈറ്റിൽ പ്രവർത്തിക്കുന്ന നിന്റെ സ്വകാര്യ അസിസ്റ്റന്റാണ്.";

  if (matches(/^ente peru (?:parayu|tell|say)$/, /^ente peru (?:entha|enthaa|etha|ethaa)$/,
    /^(?:what is|whats) my name$/, /^my name entha$/, /എന്റെ പേര് പറയൂ|എന്റെ പേര് പറ|എന്റെ പേരെന്താ|എന്റെ പേര് എന്താ|എന്റെ പേര് എന്താണ്/))
    return savedName ? "നിന്റെ പേര് " + savedName + " എന്നാണ്." : "നിന്റെ പേര് ഇപ്പോൾ Profile-ൽ ചേർത്തിട്ടില്ല. Profile-ൽ പേര് ചേർക്കാം, അല്ലെങ്കിൽ “എന്റെ പേര് Ragh” എന്ന് പറയാം.";

  if (matches(/^njan aara$/, /^(?:who am i|who i am)$/, /ഞാൻ ആരാണ്|ഞാനാരാണ്/))
    return savedName ? "നീ " + savedName + " ആണ്. Profile-ൽ സൂക്ഷിച്ചിരിക്കുന്ന വിവരമനുസരിച്ചാണ് ഞാൻ പറയുന്നത്." :
      "നിന്റെ പേര് ഇപ്പോൾ Profile-ൽ ഇല്ല. Profile-ൽ പേര് ചേർത്താൽ അത് ഉപയോഗിച്ച് മറുപടി നൽകാം.";

  if (matches(/^(?:എന്റെ|ente)\s+(?:വെബ്സൈറ്റിന്റെ|website)\s+(?:പേര്|name)\s+(?:എന്താണ്|entha|enthaa)|^(?:what is|whats) my website(?:'s name)?$/)) {
    const site = data.memories.find(x => x.startsWith("വെബ്സൈറ്റ്:"));
    return site ? "നിന്റെ വെബ്സൈറ്റിന്റെ പേര് " + site.replace(/^വെബ്സൈറ്റ്:\s*/, "") + " എന്നാണ്." :
      "നിന്റെ വെബ്സൈറ്റിന്റെ പേര് Memory-യിൽ ഇതുവരെ സൂക്ഷിച്ചിട്ടില്ല. “എന്റെ വെബ്സൈറ്റിന്റെ പേര് MIVQO എന്നാണ്” എന്ന് പറയാം.";
  }
  if (matches(/ബൈക്കിന്റെ ബജറ്റ്|ബൈക്ക്.*ബജറ്റ്|budget.*bike|bike.*budget|വാങ്ങാനുള്ള.*ബജറ്റ്/)) {
    const budget = data.memories.find(x => x.startsWith("ബജറ്റ്: ബൈക്ക്"));
    return budget ? "ബൈക്ക് വാങ്ങാനുള്ള നിന്റെ ബജറ്റ് " + budget.replace(/^ബജറ്റ്: ബൈക്ക്\s*/, "") + " ആണ്." :
      "ബൈക്കിനുള്ള ബജറ്റ് Memory-യിൽ ഇതുവരെ സൂക്ഷിച്ചിട്ടില്ല.";
  }

  if (matches(/^(?:chatgpt|chat gpt) aara$/, /^(?:what is|whats) chatgpt$/, /chatgpt.*(?:ആരാണ്|എന്താണ്)|ചാറ്റ്ജിപിടി.*(?:ആരാണ്|എന്താണ്)/))
    return "ChatGPT എന്നത് OpenAI വികസിപ്പിച്ച AI സഹായിയാണ്. ചോദ്യങ്ങൾക്ക് മറുപടി നൽകാനും എഴുതാനും പഠിക്കാനും കോഡ് തയ്യാറാക്കാനും സഹായിക്കും.";

  if (matches(/what do you know about me|tell me about myself|എന്നെപ്പറ്റി|എന്നെ കുറിച്ച്|എന്നെക്കുറിച്ച്|എന്തൊക്കെ അറിയാം|എന്തൊക്കെയാണ് അറിയാവുന്നത്/)) {
    const p = data.profile;
    const details = [savedName ? "പേര്: " + savedName : "", p.style ? "സ്റ്റൈൽ: " + p.style : "",
      p.budget ? "ബജറ്റ്: " + p.budget : "", p.notes ? "മറ്റ് കുറിപ്പുകൾ: " + p.notes : "", ...data.memories].filter(Boolean);
    return details.length ? "നിന്നെക്കുറിച്ച് Profile-ലും Memory-യിലും ഉള്ളത്:\n" + details.join("\n") :
      "ഇപ്പോൾ നിന്റെ Profile-ൽ വിവരങ്ങളൊന്നും ചേർത്തിട്ടില്ല.";
  }

  if (matches(/^(?:hi|hello|hey|hai|ഹായ്|ഹലോ|നമസ്കാരം)(?: jarvis)?$/))
    return "ഹായ്! പറയൂ, എന്താണ് സഹായം വേണ്ടത്?";
  if (matches(/^(?:oho|aha|oh|ശരി|ഓഹോ|ആഹാ|അതെ|seri|ok|okay|ശെരി)$/))
    return "മനസ്സിലായി. തുടരൂ, എന്തെങ്കിലും ചോദിക്കാനുണ്ടോ?";
  if (matches(/^(?:thanks|thank you|thankyou|nanni|നന്ദി|വളരെ നന്ദി)$/))
    return "സന്തോഷം. വേറെ എന്തെങ്കിലും സഹായം വേണമെങ്കിൽ പറയൂ.";
  if (matches(/^(?:bye|goodbye|pinne kanam|പിന്നെ കാണാം|ബൈ)$/))
    return "ശരി, പിന്നെ കാണാം. ആവശ്യമുള്ളപ്പോൾ JARVIS-നെ തുറക്കാം.";
  if (matches(/^(?:sukhamano|sukham aano|how are you|how r u|സുഖമാണോ)$/))
    return "എനിക്ക് സുഖം! നിനക്ക് എന്ത് സഹായമാണ് വേണ്ടത്?";
  if (matches(/^(?:entha vishesham|enthokke und|whats up|what is up)$/))
    return "പ്രത്യേകിച്ച് ഒന്നുമില്ല. നിനക്ക് ഇന്ന് എന്താണ് ചെയ്യാനുള്ളത്?";

  if (matches(/what can you do|how can you help|your capabilities|your features|ninakku entho(kke)? cheyyan pattum|ninakku entha cheyyan kazhiyum|ninakku entha ariyam|നിനക്ക് എന്തൊക്കെ ചെയ്യാൻ പറ്റും|നിനക്ക് എന്ത് ചെയ്യാൻ കഴിയും|നിന്റെ കഴിവുകൾ/))
    return "എനിക്ക് ഇപ്പോൾ ചെയ്യാൻ കഴിയുന്നത്:\n• Profile-ൽ പേര്, ഇഷ്ടങ്ങൾ, ബജറ്റ്, കുറിപ്പുകൾ സൂക്ഷിക്കുകയും തിരിച്ചുപറയുകയും ചെയ്യാം.\n• Memory-യിൽ നീ പറഞ്ഞ ഇഷ്ടങ്ങളും വിവരങ്ങളും ഓർമ്മിക്കാം.\n• Planner-ലെ റിമൈൻഡറുകൾ കാണിക്കാം.\n• Money Manager-ലെ വരുമാനം, ചെലവ്, സേവിങ്സ്, കടം എന്നിവയുടെ കണക്ക് പറയാം.\n• അടിസ്ഥാന കണക്കുകൾ ചെയ്യാം.\n• മലയാളം, Manglish, English എന്നിവയിലെ പിന്തുണയുള്ള ചോദ്യങ്ങൾ കൈകാര്യം ചെയ്യാം.\nഎന്നാൽ ഇത് ഇപ്പോൾ API-യോ വലിയ AI മോഡലോ ഇല്ലാത്ത local engine ആണ്; അതിനാൽ എല്ലാ വിഷയങ്ങളിലും സ്വതന്ത്രമായി അറിവോടെ മറുപടി നൽകാൻ കഴിയില്ല.";

  if (matches(/^(?:athentha|ath entha|entha|engane|enthinu|enthukond|pinne|appo|eppo|evide|aarkku|ath engane|അതെന്താ|എങ്ങനെ|എന്തുകൊണ്ട്|പിന്നെ)$/))
    return previousAssistant ? "മുമ്പത്തെ മറുപടിയിലെ ഏത് ഭാഗത്തെക്കുറിച്ചാണ് ചോദിക്കുന്നത്? ആ വാക്കോ വാചകമോ പറഞ്ഞാൽ കൂടുതൽ വ്യക്തമായി വിശദീകരിക്കാം." :
      "എന്തിനെക്കുറിച്ചാണ് ചോദിക്കുന്നത്? കുറച്ച് കൂടി വിശദമായി പറയാമോ?";
  if (matches(/^(?:aarude|aarde|arude|ആരുടേ|ആരുടെ|ആരുടെയാണ്)$/)) {
    if (/JARVIS|അസിസ്റ്റന്റ്|assistant/i.test(previousAssistant)) return "ഞാൻ നിന്റെ അസിസ്റ്റന്റാണ് — നിനക്കായി സഹായിക്കാനാണ് JARVIS.";
    return "ആരുടെയാണെന്ന് ചോദിക്കുന്നത് ഏത് കാര്യത്തെക്കുറിച്ചാണ്?";
  }

  const arithmetic = calculate(question);
  if (arithmetic !== null) return "കണക്ക്: " + arithmetic.toLocaleString("en-IN", { maximumFractionDigits: 8 });

  if (matches(/what do i like|my interests|എന്താണ് എനിക്ക് ഇഷ്ടം|എനിക്ക് എന്താണ് ഇഷ്ടം|എന്റെ ഇഷ്ടങ്ങൾ/)) {
    const likes = data.memories.filter(x => x.startsWith("ഇഷ്ടം:"));
    return likes.length ? "നീ പറഞ്ഞ ഇഷ്ടങ്ങൾ: " + likes.map(x => x.slice(6)).join(", ") :
      "നിന്റെ ഇഷ്ടങ്ങൾ Memory-യിൽ ഇതുവരെ ചേർത്തിട്ടില്ല. “എനിക്ക് pizza ഇഷ്ടമാണ്” എന്ന് പറയാം.";
  }
  if (matches(/എന്റെ ശൈലി|എന്റെ സംസാര|എന്റെ ഭാഷ|my style/))
    return "നിന്റെ സന്ദേശങ്ങളിൽ നിന്ന് മലയാളം, Manglish, English ഉപയോഗം കണക്കാക്കുന്നുണ്ട്. ഇതുവരെ മലയാളം " + l.malayalamMessages +
      ", Manglish " + l.manglishMessages + ", English " + l.englishMessages + " സന്ദേശങ്ങൾ ലഭിച്ചു.";
  if (matches(/^(?:what did i say|last message|what was my last message|ഞാൻ എന്താണ് പറഞ്ഞത്|ഞാൻ അവസാനം എന്ത് പറഞ്ഞു|മുമ്പ് പറഞ്ഞത്)$/))
    return previousUser ? "നീ മുമ്പ് പറഞ്ഞത്: “" + previousUser + "”" : "ഈ ചാറ്റിൽ ഇതിന് മുമ്പുള്ള സന്ദേശം കണ്ടെത്താനായില്ല.";

  if (matches(/കടം|തരാനുണ്ട്|കിട്ടാനുണ്ട്|വാങ്ങാനുണ്ട്|debt|loan/)) {
    const a = data.debts.filter(x => x.kind === "they_owe").reduce((s, x) => s + x.amount - x.paid, 0);
    const b = data.debts.filter(x => x.kind === "i_owe").reduce((s, x) => s + x.amount - x.paid, 0);
    return "നിനക്ക് ലഭിക്കാനുള്ളത്: " + money(a) + ". നീ നൽകാനുള്ളത്: " + money(b) + ". വിശദാംശങ്ങൾ Money Manager-ൽ കാണാം.";
  }
  if (matches(/ചെലവ്|വരുമാനം|സേവിങ്|പണം|balance|money|expense|income|saving/)) {
    const s = data.entries.reduce((a, x) => { a[x.kind] += x.amount; return a; }, { income: 0, expense: 0, saving: 0 });
    return "വരുമാനം " + money(s.income) + ", ചെലവ് " + money(s.expense) + ", സേവിങ്സ് " + money(s.saving) +
      ". കണക്കിലെ ബാക്കി " + money(s.income - s.expense - s.saving) + ".";
  }
  if (matches(/റിമൈൻഡർ|ഓർമ്മിപ്പി|എന്തൊക്കെ ചെയ്യാനുണ്ട്|tasks|plan|reminder/)) {
    const reminders = data.reminders.filter(x => !x.done);
    return reminders.length ? "പൂർത്തിയാക്കാത്ത ഓർമ്മപ്പെടുത്തലുകൾ:\n" +
      reminders.map(x => "• " + x.title + " — " + new Date(x.when).toLocaleString("ml-IN")).join("\n") :
      "പൂർത്തിയാക്കാത്ത റിമൈൻഡറുകളില്ല.";
  }

  // Avoid fuzzy memory matches: common words such as "today" or "I" must
  // never cause an unrelated old memory to become the answer.
  if (matches(/^(?:help|sahayam|സഹായം)$/))
    return "എന്ത് സഹായമാണ് വേണ്ടത്? ഉദാഹരണത്തിന് Profile, Memory, Reminder, Money Manager, കണക്കുകൾ എന്നിവയിൽ സഹായിക്കാം.";
  return "ഈ ചോദ്യം മനസ്സിലാക്കാൻ ആവശ്യമായ വ്യക്തമായ വിവരം ഇപ്പോഴത്തെ local engine-ൽ ഇല്ല. തെറ്റായ മറുപടി ഉണ്ടാക്കില്ല. കുറച്ച് കൂടി വിശദമായി ചോദിക്കാമോ?";
}
export function learnFromStatement(message: string): string | null {
  const value = message.normalize("NFC").trim().replace(/[.!?]+$/g, "").trim();
  const site = value.match(/^(?:എന്റെ\s+വെബ്സൈറ്റിന്റെ\s+പേര്|ente\s+website(?:nte)?\s+peru|my\s+website(?:'s name)?\s+is|website\s+name\s+is)\s+(.+?)(?:\s+(?:എന്നാണ്|ആണ്|ennu|aanu))?$/i);
  if (site?.[1]) return "വെബ്സൈറ്റ്: " + site[1].trim();
  const bikeContext = /ബൈക്ക്|bike|വാങ്ങണം|വാങ്ങാൻ|buy/i.test(value);
  const hasLakh = /ഒരു\s*ലക്ഷം|ഒരുലക്ഷം|one\s+lakh|1\s+lakh/i.test(value);
  const budgetMatch = value.match(/(?:ബജറ്റ്|budget)\s*(?:ആയി|ഉണ്ട്|of|is)?\s*(₹?\s*[\d,]+\s*(?:രൂപ|rupees)?)/i);
  if (bikeContext && (hasLakh || budgetMatch)) {
    let amount = hasLakh ? "₹1,00,000" : "";
    if (!amount && budgetMatch?.[1]) {
      const n = Number(budgetMatch[1].replace(/[^\d.]/g, ""));
      if (Number.isFinite(n) && n > 0) amount = "₹" + n.toLocaleString("en-IN");
    }
    if (amount) return "ബജറ്റ്: ബൈക്ക് " + amount;
  }
  const patterns = [
    /^(?:enikku|എനിക്ക്)\s+(.+?)\s+(?:ishtam(?:aanu)?|ഇഷ്ടമാണ്|ഇഷ്ടം)$/i,
    /^(?:i like|i love)\s+(.+)$/i,
    /^(?:ente favourite|my favourite|എന്റെ ഇഷ്ടപ്പെട്ടത്)\s+(.+)$/i
  ];
  for (const pattern of patterns) { const match = value.match(pattern); if (match?.[1]) return "ഇഷ്ടം: " + match[1].trim(); }
  const fact = value.match(/^(?:ormikkanam|ഓർമ്മിക്കണം|remember)\s*[:,-]?\s*(.+)$/i);
  if (fact?.[1]) return "വിവരം: " + fact[1].trim();
  return null;
}
