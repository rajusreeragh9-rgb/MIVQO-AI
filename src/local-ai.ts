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
  const value = message.trim().replace(/[.!?,،؛:]+$/g, "").replace(/\s+/g, " ").trim();
  const match = value.match(/^(?:(?:ente|entte|entey|enttee|enre|എന്റെ)\s+(?:peru|peeru|പേര്)|my\s+name\s+is|i\s+am|ഞാൻ)\s+(.+)$/i);
  if (!match) return null;
  const name = match[1].trim().replace(/\s+/g, " ").replace(/[.!?,،؛:]+$/g, "");
  if (!name || name.length > 40 || /^(?:para|parayu|paray|paranju|tell|say|please|entha|enthaa|etha|ethaa|what|is|aara|aaranu|who|എന്താ|എന്താണ്|ഏതാണ്|പറ|പറയൂ|പറയുക)$/i.test(name)) return null;
  return name.split(" ").map(part => part.charAt(0).toLocaleUpperCase("en-US") + part.slice(1)).join(" ");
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
  const q = normalizeMessage(question);
  const l = { ...emptyLearning(), ...(data.learning || {}) };
  const assistantName = [
    /\b(ninte|nintte|ninnde|ningalude)\s+peru\s+(entha|enthaa|etha|ethaa)/,
    /\b(ninakk|ninakku)\s+peru\s+(entha|enthaa)/,
    /നിന്റെ\s*പേര്|നിങ്ങളുടെ\s*പേര്|പേര്\s*എന്താ/,
    /what is your name|whats your name|who are you|your name/
  ];
  if (has(q, assistantName)) return "എന്റെ പേര് JARVIS എന്നാണ്. ഞാൻ നിനക്കായി പ്രവർത്തിക്കുന്ന വ്യക്തിഗത അസിസ്റ്റന്റാണ്.";

  const savedName = data.profile.name && !/^(?:para|parayu|paray|tell|say|please)$/i.test(data.profile.name.trim()) ? data.profile.name : "";

  if (has(q, [
    /^(?:ente|entte|entey|enttee|enre)\s+peru\s+(?:para|parayu|paray|tell|say)$/,
    /എന്റെ പേര് പറയൂ|എന്റെ പേര് പറ|പേര് പറയൂ/,
    /എന്റെ പേര് എന്താ|എന്റെ പേരെന്താ/,
    /\b(ente|entte|entey|enttee)\s+peru\s+(entha|enthaa|etha|ethaa)/,
    /what is my name|whats my name|my name entha|my name etha/
  ])) {
    return savedName ? "നിന്റെ പേര് " + savedName + " എന്നാണ്." : "നിന്റെ പേര് എനിക്ക് ഇതുവരെ അറിയില്ല. “എന്റെ പേര് Ragh” എന്ന് പറഞ്ഞാൽ ഞാൻ സൂക്ഷിക്കാം.";
  }

  if (has(q, [/^(?:njn|njan|njaan|ഞാൻ)\s+(?:aara|aaranu|aaraan|ആരാണ്|ആരാ)$/, /ഞാൻ ആരാണ്|ഞാനാരാണ്/])) {
    return savedName ? "നീ " + savedName + " ആണ്. ഇത്രയേറെ വിവരമാണ് ഇപ്പോൾ നിന്റെ Profile-ൽ ഉള്ളത്." : "നീ ആരാണെന്ന് ഉറപ്പായി പറയാൻ നിന്റെ പേര് Profile-ൽ ചേർത്തിട്ടില്ല. “എന്റെ പേര് Ragh” എന്ന് പറഞ്ഞാൽ ഞാൻ ഓർമ്മിക്കാം.";
  }

  // A short follow-up such as "Aarde?" depends on the immediately preceding topic.
  const previousAssistant = [...history].reverse().find(x => x.role === "assistant")?.content || "";
  if (/^(aarude|aarde|arude|ആരുടേ|ആരുടെ|ആരുടെയാണ്)$/.test(q)) {
    if (/JARVIS|അസിസ്റ്റന്റ്|assistant/i.test(previousAssistant))
      return "ഞാൻ നിന്റെ അസിസ്റ്റന്റാണ് — നിനക്കായി സഹായിക്കാനാണ് JARVIS.";
    return "ആരുടെയാണെന്ന് ചോദിക്കുന്നത് ഏത് കാര്യത്തെക്കുറിച്ചാണ്? കുറച്ച് കൂടി പറയാമോ?";
  }

  if (/^(ooho|oho|ohho|aha|aaha|oh|okay|ok|seri|sheri|ശരി|ഓഹോ|ആഹാ|അതെ)$/.test(q))
    return "അതെ! മനസ്സിലായി. വേറെ എന്തെങ്കിലും സഹായം വേണോ?";

  if (/^(hi|hello|hey|ഹായ്|ഹലോ|നമസ്കാരം|ഹായ് ജാർവിസ്)(?:\s|$)/.test(q))
    return "ഹായ്! പറയൂ, എന്താണ് സഹായം വേണ്ടത്?";

  if (has(q, [
    /നിനക്ക്\s*എന്തൊക്കെ\s*ചെയ്യാൻ\s*പറ്റും/,
    /നിനക്ക്\s*എന്ത്\s*ചെയ്യാൻ\s*കഴിയും/,
    /\b(ninakk|ninakku|ninkk)\s+(enthokke|enthoke|entha)\s+(cheyyan|cheyyanokke)\s+(pattum|kazhiyum)/,
    /\b(what can you do|how can you help|your capabilities|what are your features)\b/,
    /നിന്റെ\s*കഴിവുകൾ|എന്തൊക്കെ\s*സഹായം\s*ചെയ്യും/
  ])) {
    return "എനിക്ക് ഇപ്പോൾ ചെയ്യാൻ കഴിയുന്നത്:\n• മലയാളം, Manglish, English ചാറ്റ് ചോദ്യങ്ങൾക്ക് പിന്തുണയുള്ള മറുപടികൾ നൽകുക.\n• നീ പറഞ്ഞ പേര്, ഇഷ്ടങ്ങൾ, വിവരങ്ങൾ Memory-യിൽ സൂക്ഷിച്ച് തിരിച്ചുപറയുക.\n• Planner-ൽ റിമൈൻഡറുകളും ദിവസത്തെ കാര്യങ്ങളും ചേർക്കുക.\n• Money Manager-ൽ വരുമാനം, ചെലവ്, സേവിങ്സ്, കടം എന്നിവയുടെ കണക്ക് നോക്കുക.\n• ലളിതമായ കണക്കുകൾ ചെയ്യുക.\n• നിന്റെ Profile വിവരങ്ങൾ ഉപയോഗിച്ച് മറുപടി നൽകുക.\nഇപ്പോൾ എനിക്ക് സ്വതന്ത്രമായി ഇന്റർനെറ്റിൽ തിരയാനോ എല്ലാ വിഷയങ്ങളിലും ChatGPT പോലെ മറുപടി നൽകാനോ കഴിയില്ല. ഞാൻ ഇപ്പോൾ API ഇല്ലാത്ത local engine ആണ്.";
  }

  if (has(q, [/നീ ആരാണ്|നീ എന്താണ്|നീ എന്താ/, /\b(nee|ni)\s+aara(anu)?\b/, /\bwho are you\b/]))
    return "ഞാൻ JARVIS ആണ് — നിന്റെ സ്വകാര്യ personal assistant. ഈ വെബ്സൈറ്റിലെ Local Intelligence Engine ഉപയോഗിച്ചാണ് മറുപടി നൽകുന്നത്.";

  const arithmetic = calculate(question);
  if (arithmetic !== null) return "കണക്ക്: " + arithmetic.toLocaleString("en-IN", { maximumFractionDigits: 8 });

  if (has(q, [/എന്താണ് എനിക്ക് ഇഷ്ടം|എനിക്ക് എന്താണ് ഇഷ്ടം|what do i like|my interests|എന്റെ ഇഷ്ടങ്ങൾ/])) {
    const likes = data.memories.filter(x => x.startsWith("ഇഷ്ടം:"));
    return likes.length ? "നീ പറഞ്ഞ ഇഷ്ടങ്ങൾ: " + likes.map(x => x.slice(6)).join(", ") : "നിന്റെ ഇഷ്ടങ്ങൾ ഞാൻ ഇതുവരെ പഠിച്ചിട്ടില്ല. “എനിക്ക് pizza ഇഷ്ടമാണ്” എന്ന് പറഞ്ഞാൽ പഠിക്കാം.";
  }
  if (has(q, [/എന്നെപ്പറ്റി|എന്നെ കുറിച്ച്|എന്തൊക്കെ അറിയാം|what do you know about me/])) {
    const p = data.profile;
    return "ഇതുവരെ ഞാൻ പഠിച്ചിട്ടുള്ളത്:\n" + (p.name ? "പേര്: " + p.name + "\n" : "") +
      (p.style ? "സ്റ്റൈൽ: " + p.style + "\n" : "") + (p.budget ? "ബജറ്റ്: " + p.budget + "\n" : "") +
      (p.notes ? "മറ്റ് കുറിപ്പുകൾ: " + p.notes + "\n" : "") +
      "സംഭാഷണങ്ങൾ: " + l.messagesSeen + "\nഭാഷ: മലയാളം " + l.malayalamMessages +
      ", Manglish " + l.manglishMessages + ", English " + l.englishMessages +
      (data.memories.length ? "\nഓർമ്മകൾ: " + data.memories.join("; ") : "");
  }
  if (has(q, [/എന്റെ ശൈലി|എന്റെ സംസാര|എന്റെ ഭാഷ|എങ്ങനെ സംസാരിക്കാറ്/]))
    return "നിന്റെ സന്ദേശങ്ങളിൽ നിന്ന് ഭാഷയും വാക്കുകളുടെ നീളവും കണക്കാക്കുന്നുണ്ട്. മലയാളം " + l.malayalamMessages +
      ", Manglish " + l.manglishMessages + ", English " + l.englishMessages + " സന്ദേശങ്ങൾ. ഇഷ്ടമുള്ള മറുപടി ശൈലി: " +
      (l.preferredReply === "unknown" ? "ഇനിയും വ്യക്തമായിട്ടില്ല" : l.preferredReply) + ".";

  if (has(q, [/കടം|തരാനുണ്ട്|കിട്ടാനുണ്ട്|വാങ്ങാനുണ്ട്|debt|loan/])) {
    const a = data.debts.filter(x => x.kind === "they_owe").reduce((s, x) => s + x.amount - x.paid, 0);
    const b = data.debts.filter(x => x.kind === "i_owe").reduce((s, x) => s + x.amount - x.paid, 0);
    return "നിനക്ക് ലഭിക്കാനുള്ളത്: " + money(a) + ". നീ നൽകാനുള്ളത്: " + money(b) + ". വിശദാംശങ്ങൾ Money Manager-ൽ കാണാം.";
  }
  if (has(q, [/ചെലവ്|വരുമാനം|സേവിങ്|പണം|balance|money|expense|income|saving/])) {
    const s = data.entries.reduce((a, x) => { a[x.kind] += x.amount; return a; }, { income: 0, expense: 0, saving: 0 });
    return "വരുമാനം " + money(s.income) + ", ചെലവ് " + money(s.expense) + ", സേവിങ്സ് " + money(s.saving) +
      ". കണക്കിലെ ബാക്കി " + money(s.income - s.expense - s.saving) + ".";
  }
  if (has(q, [/റിമൈൻഡർ|ഓർമ്മിപ്പി|എന്തൊക്കെ ചെയ്യാനുണ്ട്|tasks|plan|reminder/])) {
    const r = data.reminders.filter(x => !x.done);
    return r.length ? "പൂർത്തിയാക്കാത്ത ഓർമ്മപ്പെടുത്തലുകൾ:\n" + r.map(x => "• " + x.title + " — " + new Date(x.when).toLocaleString("ml-IN")).join("\n") : "പൂർത്തിയാക്കാത്ത റിമൈൻഡറുകളില്ല.";
  }
  if (has(q, [/ഞാൻ എന്താണ് പറഞ്ഞത്|ഞാൻ അവസാനം എന്ത് പറഞ്ഞു|what did i say|last message|മുമ്പ് പറഞ്ഞത്/])) {
    const previous = [...history].reverse().find(x => x.role === "user" && x.content !== question);
    return previous ? "നീ മുമ്പ് പറഞ്ഞത്: “" + previous.content + "”" : "ഈ ചാറ്റിൽ ഇതിന് മുമ്പുള്ള സന്ദേശം കണ്ടെത്താനായില്ല.";
  }
  if (has(q, [/ചുരുക്കി|short ആയി|brief ആയി/])) return "ശരി. ഇനി മറുപടികൾ കഴിയുന്നത്ര ചുരുക്കി നൽകാം.";
  if (has(q, [/വിശദമായി|detail ആയി|step by step/])) return "ശരി. ഇനി ആവശ്യമായിടത്ത് ഘട്ടംഘട്ടമായി വിശദീകരിക്കാം.";

  const matchedMemory = data.memories.find(x => {
    const terms = x.toLocaleLowerCase("en-IN").split(/[\s:]+/).filter(t => t.length > 2);
    return terms.some(t => q.includes(t));
  });
  if (matchedMemory) return "നീ മുമ്പ് സൂക്ഷിക്കാൻ പറഞ്ഞ വിവരം: " + matchedMemory;
  return "ഈ ചോദ്യം ഇപ്പോഴത്തെ local engine-ന് വ്യക്തമായി മനസ്സിലായില്ല. തെറ്റായ മറുപടി നൽകില്ല. മറ്റൊരു രീതിയിൽ ചോദിക്കാമോ?";
}
export function learnFromStatement(message: string): string | null {
  const value = message.trim().replace(/[.!?]+$/g, "").trim();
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
