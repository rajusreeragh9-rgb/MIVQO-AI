export type PersonalLearning = {
  messagesSeen: number;
  typedMessages: number;
  voiceMessages: number;
  malayalamMessages: number;
  manglishMessages: number;
  englishMessages: number;
  averageWords: number;
  preferredReply: "short" | "detailed" | "unknown";
  examples: string[];
  learnedAt: string;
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
    preferredReply: /ചുരുക്കി|short ആയി|brief ആയി|ചെറിയ മറുപടി/i.test(text) ? "short" :
      /വിശദമായി|detail ആയി|step by step|വിശദീകരി/i.test(text) ? "detailed" : p.preferredReply,
    examples: [...p.examples, text.slice(0, 240)].slice(-12),
    learnedAt: new Date().toISOString()
  };
}
export function extractUserName(message: string): string | null {
  const value = message.trim().replace(/[.!?,،؛:]+$/g, "").replace(/\\s+/g, " ").trim();
  // Accept common Manglish spellings users type for "ente peru".
  const match = value.match(/^(?:ente|entte|entey|enttee|enre|എന്റെ)\\s+(?:peru|peeru|പേര്)\\s+(.+)$/i);
  if (!match) return null;
  const name = match[1].trim().replace(/\\s+/g, " ").replace(/[.!?,،؛:]+$/g, "");
  if (!name || name.length > 40 || /^(?:entha|enthaa|etha|ethaa|what|is|എന്താ|എന്താണ്|ഏതാണ്)$/i.test(name)) return null;
  return name.split(" ").map(part => part.charAt(0).toLocaleUpperCase("en-US") + part.slice(1)).join(" ");
}
const money = (n:number) => "₹" + n.toLocaleString("en-IN");
export function personalReply(question: string, data: PersonalData): string {
  const q = question.toLowerCase();
  const normalized = q.replace(/[?.,!،؛:]+/g, " ").replace(/\s+/g, " ").trim();
  const l = { ...emptyLearning(), ...(data.learning || {}) };
  const asksAssistantName = /(നിന്റെ|നിങ്ങളുടെ)\s*പേര്|നിന്റെ\s*പേരെന്താ|പേര്\s*എന്താ|n+i+n+t+e?\s+p+e+r+u\s+e+n+t+h+a|n+i+n+d+e?\s+p+e+r+u\s+e+n+t+h+a|n+i+n+t+t+e\s+p+e+r+u|ningalude\s+peru|what is your name|whats your name|who are you|your name/.test(normalized);
  if (asksAssistantName) return "എന്റെ പേര് JARVIS എന്നാണ്. ഞാൻ നിന്റെ വ്യക്തിഗത AI അസിസ്റ്റന്റാണ്.";
  if (/എന്റെ പേര് എന്താ|എന്റെ പേരെന്താ|ente peru entha|entte peru entha|ente peru etha|entte peru etha|entey peru etha|enttee peru etha|ente peru enthaanu|what is my name|whats my name|my name entha|my name etha/.test(normalized)) return data.profile.name ? "നിന്റെ പേര് "+data.profile.name+" എന്നാണ്." : "നിന്റെ പേര് എനിക്ക് ഇതുവരെ അറിയില്ല. “എന്റെ പേര് Sreeragh” എന്ന് പറഞ്ഞാൽ ഞാൻ പ്രൊഫൈലിൽ സൂക്ഷിക്കാം.";
  if (/എന്താണ് എനിക്ക് ഇഷ്ടം|എനിക്ക് എന്താണ് ഇഷ്ടം|what do i like|my interests|എന്റെ ഇഷ്ടങ്ങൾ/.test(normalized)) {
    const likes = data.memories.filter(x => x.startsWith("ഇഷ്ടം:"));
    return likes.length ? "നീ പറഞ്ഞ ഇഷ്ടങ്ങൾ: " + likes.map(x => x.slice(6)).join(", ") : "നിന്റെ ഇഷ്ടങ്ങൾ ഞാൻ ഇതുവരെ പഠിച്ചിട്ടില്ല. “എനിക്ക് pizza ഇഷ്ടമാണ്” എന്ന് പറഞ്ഞാൽ പഠിക്കാം.";
  }
  if (/എന്നെപ്പറ്റി|എന്നെ കുറിച്ച്|എന്തൊക്കെ അറിയാം|what do you know about me/.test(q)) {
    const p = data.profile;
    return "ഇതുവരെ ഞാൻ പഠിച്ചിട്ടുള്ളത്:\n" +
      (p.name ? "പേര്: "+p.name+"\n" : "") +
      (p.style ? "സ്റ്റൈൽ: "+p.style+"\n" : "") +
      (p.budget ? "ബജറ്റ്: "+p.budget+"\n" : "") +
      (p.notes ? "മറ്റ് കുറിപ്പുകൾ: "+p.notes+"\n" : "") +
      "സംഭാഷണങ്ങൾ: "+l.messagesSeen+" · ടൈപ്പ്: "+l.typedMessages+" · വോയ്സ്: "+l.voiceMessages+
      "\nഭാഷാ രീതി: മലയാളം "+l.malayalamMessages+", Manglish "+l.manglishMessages+", English "+l.englishMessages+
      "\nശരാശരി സന്ദേശ ദൈർഘ്യം: "+l.averageWords+" വാക്കുകൾ."+
      (data.memories.length ? "\nനീ പഠിപ്പിച്ച വിവരങ്ങൾ: "+data.memories.join("; ") : "");
  }
  if (/എന്റെ ശൈലി|എന്റെ സംസാര|എന്റെ ഭാഷ|എങ്ങനെ സംസാരിക്കാറ്/.test(q)) return "നിന്റെ സന്ദേശങ്ങളിൽ നിന്ന് ഭാഷയും വാക്കുകളുടെ നീളവും ഞാൻ പ്രാദേശികമായി കണക്കാക്കുന്നുണ്ട്. ഇപ്പോൾ മലയാളം "+l.malayalamMessages+", Manglish "+l.manglishMessages+", English "+l.englishMessages+" സന്ദേശങ്ങളാണ് കണ്ടത്. ഇഷ്ടമുള്ള മറുപടി ശൈലി: "+(l.preferredReply==="unknown"?"ഇനിയും വ്യക്തമായിട്ടില്ല":l.preferredReply)+".";
  if (/കടം|തരാനുണ്ട്|കിട്ടാനുണ്ട്|വാങ്ങാനുണ്ട്/.test(q)) {
    const a=data.debts.filter(x=>x.kind==="they_owe").reduce((s,x)=>s+x.amount-x.paid,0);
    const b=data.debts.filter(x=>x.kind==="i_owe").reduce((s,x)=>s+x.amount-x.paid,0);
    return "നിനക്ക് ലഭിക്കാനുള്ളത്: "+money(a)+". നീ നൽകാനുള്ളത്: "+money(b)+". വിശദാംശങ്ങൾ Money Manager-ൽ കാണാം.";
  }
  if (/ചെലവ്|വരുമാനം|സേവിങ്|പണം|balance|money/.test(q)) {
    const s=data.entries.reduce((a,x)=>{a[x.kind]+=x.amount;return a;},{income:0,expense:0,saving:0});
    return "വരുമാനം "+money(s.income)+", ചെലവ് "+money(s.expense)+", സേവിങ്സ് "+money(s.saving)+". കണക്കിലെ ബാക്കി "+money(s.income-s.expense-s.saving)+".";
  }
  if (/റിമൈൻഡർ|ഓർമ്മിപ്പി|എന്തൊക്കെ ചെയ്യാനുണ്ട്|tasks|plan/.test(q)) {
    const r=data.reminders.filter(x=>!x.done);
    return r.length ? "പൂർത്തിയാക്കാത്ത ഓർമ്മപ്പെടുത്തലുകൾ:\n"+r.map(x=>"• "+x.title+" — "+new Date(x.when).toLocaleString("ml-IN")).join("\n") : "പൂർത്തിയാക്കാത്ത റിമൈൻഡറുകളില്ല.";
  }
  if (/നമസ്കാരം|ഹായ്|ഹലോ|hello|hi\b/.test(q)) return "ഹായ്! പറയൂ, എന്താണ് സഹായം വേണ്ടത്?";
  if (/ചുരുക്കി|short ആയി|brief ആയി/.test(q)) return "ശരി. ഇനി മറുപടികൾ കഴിയുന്നത്ര ചുരുക്കി നൽകാം.";
  if (/വിശദമായി|detail ആയി|step by step/.test(q)) return "ശരി. ഇനി ആവശ്യമായിടത്ത് ഘട്ടംഘട്ടമായി വിശദീകരിക്കാം.";
  return "നീ പറഞ്ഞത് ഞാൻ ഈ ബ്രൗസറിൽ പഠനത്തിനായി സൂക്ഷിച്ചു. ഇപ്പോഴത്തെ എന്റെ Local Intelligence Engine-ന് ഈ ചോദ്യം ഉറപ്പോടെ ഉത്തരം നൽകാൻ കഴിയുന്നില്ല. തെറ്റായ വിവരം ഉണ്ടാക്കുന്നതിനുപകരം അത് തുറന്നുപറയുകയാണ്. നിന്റെ Profile & Memory-യിൽ കൂടുതൽ വിവരങ്ങൾ ചേർത്താൽ വ്യക്തിഗത സഹായം മെച്ചപ്പെടും.";
}


export function learnFromStatement(message: string): string | null {
  const value = message.trim().replace(/[.!?]+$/g, "").trim();
  const patterns = [
    /^(?:enikku|എനിക്ക്)\s+(.+?)\s+(?:ishtam(?:aanu)?|ഇഷ്ടമാണ്|ഇഷ്ടം)$/i,
    /^(?:i like|i love)\s+(.+)$/i,
    /^(?:ente favourite|my favourite|എന്റെ ഇഷ്ടപ്പെട്ടത്)\s+(.+)$/i
  ];
  for (const pattern of patterns) {
    const match = value.match(pattern);
    if (match?.[1]) return "ഇഷ്ടം: " + match[1].trim();
  }
  const fact = value.match(/^(?:ormikkanam|ഓർമ്മിക്കണം|remember)\s*[:,-]?\s*(.+)$/i);
  if (fact?.[1]) return "വിവരം: " + fact[1].trim();
  return null;
}
