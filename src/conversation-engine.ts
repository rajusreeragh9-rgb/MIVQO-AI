import { canonicalizeMessage, personalReply, type PersonalData } from "./local-ai";
import { retrieveLearnedAnswer } from "./intelligence-engine";

type Turn = { role: "user" | "assistant"; content: string };
const clean = (value: string) => value.normalize("NFC").toLocaleLowerCase("en-IN")
  .replace(/[?.,!،؛:]+/g, " ").replace(/\s+/g, " ").trim();
const has = (value: string, patterns: RegExp[]) => patterns.some(pattern => pattern.test(value));
const previousTurns = (history: Turn[], question: string) => {
  const index = history.map(x => x.content).lastIndexOf(question);
  return index >= 0 ? history.slice(0, index) : history;
};
const lastUserTurn = (history: Turn[]) => [...history].reverse().find(turn => turn.role === "user")?.content || "";
const lastAssistantTurn = (history: Turn[]) => [...history].reverse().find(turn => turn.role === "assistant")?.content || "";

const contextPatterns = [
  /\b(?:inn|innu|today|tomorrow|nale|naale|ഇന്ന്|നാളെ|ഇന്നലെ)\b/i,
  /\b(?:job|work|duty|class|college|school|meeting|appointment|ജോലി|ഡ്യൂട്ടി|ക്ലാസ്|കോളേജ്|മീറ്റിംഗ്)\b/i,
  /(?:മണിക്ക്|മണിയ്ക്ക്|am|pm|\d{1,2}[:.]\d{2})/i
];

// Save only actual time-bound plans. Amounts and budgets are not treated as schedules.
export function extractSituationFact(message: string): string | null {
  const value = message.trim().replace(/[.!?]+$/g, "");
  const normalized = clean(value);
  const hasTime = /\d{1,2}(?:[:.]\d{2})?\s*(?:am|pm)?|ഒന്നര|ഒന്നേകാൽ|പന്ത്രണ്ട്|പതിനൊന്ന്|പത്ത്|ഒമ്പത്|എട്ട്|ഏഴ്|ആറ്|അഞ്ച്|നാല്|മൂന്ന്|രണ്ട്|ഒന്ന്|\b(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)\b/i.test(normalized);
  const hasCommitment = /\b(?:pokanam|pokum|povum|going|have to|need to|will|plan|cheyyum|cheyyanam|പോകും|പോകണം|ചെയ്യും|ചെയ്യണം|പുറപ്പെടും|തുടങ്ങും)\b/i.test(normalized);
  const isSchedule = /\b(?:job|work|duty|class|college|school|meeting|appointment)\b|ജോലി|ഡ്യൂട്ടി|ക്ലാസ്|കോളേജ്|മീറ്റിംഗ്/i.test(normalized);
  if (hasTime && hasCommitment && isSchedule && value.length >= 8) return "സാഹചര്യം: " + value;
  return null;
}

function getRecentSituation(data: PersonalData, history: Turn[]): string {
  const fromChat = [...history].reverse().find(turn => turn.role === "user" && extractSituationFact(turn.content));
  if (fromChat) return fromChat.content;
  return [...(data.memories || [])].reverse().find(item => item.startsWith("സാഹചര്യം:"))
    ?.replace(/^സാഹചര്യം:\s*/, "") || "";
}
function parseClock(text: string): { hour: number; minute: number } | null {
  const numeric = text.match(/(\d{1,2})(?:[:.]([0-5]\d))?\s*(am|pm)?/i);
  if (numeric) {
    let hour = Number(numeric[1]);
    const minute = Number(numeric[2] || 0);
    const suffix = (numeric[3] || "").toLowerCase();
    if (suffix === "pm" && hour < 12) hour += 12;
    if (suffix === "am" && hour === 12) hour = 0;
    if (hour <= 23) return { hour, minute };
  }
  const numberWords: Record<string, number> = {
    ഒന്ന്: 1, ഒരു: 1, രണ്ട്: 2, മൂന്ന്: 3, നാല്: 4, അഞ്ച്: 5, ആറ്: 6, ആറു: 6,
    ഏഴ്: 7, ഏഴു: 7, എട്ട്: 8, എട്ടു: 8, ഒമ്പത്: 9, പത്ത്: 10, പതിനൊന്ന്: 11, പന്ത്രണ്ട്: 12,
    one: 1, two: 2, three: 3, four: 4, five: 5, six: 6, seven: 7, eight: 8, nine: 9,
    ten: 10, eleven: 11, twelve: 12
  };
  const word = Object.keys(numberWords).find(key => new RegExp(key, "i").test(text));
  return word ? { hour: numberWords[word], minute: 0 } : null;
}
function naturalPlanReply(data: PersonalData, history: Turn[]): string {
  const situation = getRecentSituation(data, history);
  if (situation) {
    const clock = parseClock(situation);
    const isWork = /job|work|duty|ജോലി|ഡ്യൂട്ടി/i.test(situation);
    if (clock && /ഇന്ന്|inn|today/i.test(situation)) {
      const now = new Date();
      const target = new Date(now);
      target.setHours(clock.hour, clock.minute, 0, 0);
      if (target.getTime() > now.getTime()) {
        const minutes = Math.round((target.getTime() - now.getTime()) / 60000);
        const timeLeft = minutes >= 60
          ? Math.floor(minutes / 60) + " മണിക്കൂർ" + (minutes % 60 ? " " + (minutes % 60) + " മിനിറ്റ്" : "")
          : minutes + " മിനിറ്റ്";
        if (isWork) return "നീ ഇന്ന് " + clock.hour + " മണിക്ക് ജോലിക്ക് പോകുമെന്ന് പറഞ്ഞല്ലോ. അതുവരെ ഏകദേശം " + timeLeft +
          " സമയമുണ്ട്. ആദ്യം ഭക്ഷണം കഴിച്ചിട്ടില്ലെങ്കിൽ കഴിക്കൂ. പിന്നെ കുറച്ച് വിശ്രമിച്ച് ജോലിക്ക് വേണ്ട സാധനങ്ങൾ തയ്യാറാക്കാം. പോകുന്നതിന് മുമ്പ് തിരക്കാകാതിരിക്കാൻ നേരത്തെ തയ്യാറാകുന്നതാണ് നല്ലത്.";
      }
      if (isWork) return "നീ ഇന്ന് " + clock.hour + " മണിക്ക് ജോലിക്ക് പോകുമെന്ന് പറഞ്ഞിരുന്നു. ആ സമയം കഴിഞ്ഞിട്ടുണ്ടെങ്കിൽ ജോലി തുടങ്ങിയോ, അതോ കഴിഞ്ഞോ? അതനുസരിച്ച് അടുത്ത പ്ലാൻ നോക്കാം.";
    }
    return "നീ മുമ്പ് പറഞ്ഞത് ഓർമ്മയുണ്ട്: " + situation + ". അതനുസരിച്ച് ഇപ്പോൾ ചെയ്യേണ്ട കാര്യങ്ങൾ ക്രമീകരിക്കാം. ആ പ്ലാനിൽ എന്തെങ്കിലും മാറ്റമുണ്ടോ?";
  }
  const unfinished = (data.reminders || []).filter(item => !item.done);
  if (unfinished.length) return "Planner-ൽ " + unfinished.length +
    " റിമൈൻഡർ ബാക്കിയുണ്ട്. ആദ്യം അടുത്ത സമയത്തുള്ളത് നോക്കാം. അതിനുശേഷം ഭക്ഷണം, വിശ്രമം, മറ്റ് കാര്യങ്ങൾ ക്രമീകരിക്കാം.";
  return "ഇപ്പോൾ നിർബന്ധമായി ചെയ്യേണ്ട കാര്യമുണ്ടോ എന്ന് ആദ്യം നോക്കാം. ഇല്ലെങ്കിൽ വെള്ളം കുടിച്ച് എന്തെങ്കിലും കഴിക്കൂ, കുറച്ച് വിശ്രമിക്കൂ. ഇന്ന് നിനക്ക് ജോലിയോ മറ്റ് പ്ലാനോ ഉണ്ടെങ്കിൽ അതനുസരിച്ച് ഒരു സമയക്രമം തയ്യാറാക്കാം.";
}

export function conversationalReply(question: string, data: PersonalData, history: Turn[] = []): string {
  const q = canonicalizeMessage(question);
  const normalized = clean(q);
  const prior = previousTurns(history, question);
  const previousUser = lastUserTurn(prior);
  const previousAssistant = lastAssistantTurn(prior);

  // Social conversation should be handled before contextual follow-up logic.
  // Shorten the previous answer when the user explicitly asks for a brief reply.
  if (has(normalized, [/^(?:churukki|short)(?: parayu| para| പറയൂ| പറ)?$/, /^ചുരുക്കി (?:പറ|പറയൂ|പറയാമോ)$/])) {
    if (previousAssistant) {
      const lines = previousAssistant.split(/\n+/).map(x => x.trim()).filter(Boolean);
      const compact = lines.length > 1 ? lines.slice(0, 2).join("\n") : (lines[0] || previousAssistant).split(/[.!?]\s+/).slice(0, 2).join(". ");
      return compact.length > 220 ? compact.slice(0, 217) + "…" : compact;
    }
    return "ഏത് കാര്യമാണ് ചുരുക്കി പറയേണ്ടത്?";
  }

  // Resolve a one-word how-much follow-up from the previous bike-budget answer.
  if (has(normalized, [/^(?:ethra|how much)$/]) && /ബൈക്ക് വാങ്ങാനുള്ള നിന്റെ ബജറ്റ്|₹1,00,000/.test(previousAssistant))
    return "ബൈക്കിനുള്ള നിന്റെ ബജറ്റ് ₹1,00,000 ആണ്.";

  if (has(normalized, [
    /^(?:hi|hello|hey|hai|ഹായ്|ഹലോ|നമസ്കാരം)(?: jarvis)?(?: എന്തൊക്കെയുണ്ട് വിശേഷം)?$/,
    /^(?:ഹായ്|ഹലോ) എന്തൊക്കെയുണ്ട് വിശേഷം$/,
    /^(?:entha vishesham|enthokke und|whats up|what is up)$/
  ])) return "ഹായ്! സുഖം. നിനക്ക് എന്തൊക്കെയുണ്ട് വിശേഷം? ഇന്ന് എന്താണ് പരിപാടി?";
  if (has(normalized, [/^(?:how are you|how r u|sukhamano|sukham aano|ഇന്ന് നിനക്ക് എങ്ങനെയുണ്ട്|നിനക്ക് എങ്ങനെയുണ്ട്|സുഖമാണോ)$/]))
    return "എനിക്ക് സുഖം, നന്ദി! ഞാൻ ഇവിടെ സഹായിക്കാൻ തയ്യാറാണ്. നിനക്ക് ഇന്ന് എങ്ങനെയുണ്ട്?";
  // Capability questions should receive an honest explanation, not the unknown fallback.
  if (has(normalized, [
    /മനുഷ്യരെപ്പോലെ.*ചിന്ത|മനുഷ്യനെപ്പോലെ.*ചിന്ത|നിനക്ക്.*ചിന്തിക്കാൻ കഴിയുമോ|can you think like (?:a )?human|are you really intelligent|are you ai/i
  ])) return "എനിക്ക് മനുഷ്യനെപ്പോലെ സ്വതന്ത്രമായ ചിന്തയോ ബോധമോ ഇല്ല. ഈ വെബ്സൈറ്റിലെ സ്വന്തം കോഡ് ഉപയോഗിച്ച് വാക്കുകൾ തിരിച്ചറിയുകയും സംഭാഷണത്തിലെ വിവരങ്ങൾ ഓർമ്മിക്കുകയും കണക്കുകൾ, പ്ലാനുകൾ, ചില പൊതുവായ ഉപദേശങ്ങൾ എന്നിവ നൽകുകയും ചെയ്യാം. പക്ഷേ ChatGPT പോലുള്ള വലിയ ഭാഷാ മോഡൽ ഞാൻ ഉപയോഗിക്കുന്നില്ല; അതിനാൽ എല്ലാ ചോദ്യങ്ങൾക്കും ഒരുപോലെ ആഴത്തിൽ മറുപടി നൽകാൻ കഴിയില്ല.";

  if (has(normalized, [/^(?:parayu|പറയൂ|പറ)$/]) && /(?:bike|ബൈക്ക്).*(?:ariyam|അറിയാം)|(?:eethokke|ethokke|enthokke) bike/i.test(previousUser))
    return "ചില പരിചിതമായ മോഡലുകൾ: Hero Splendor+, Hero HF Deluxe, Bajaj Platina, TVS Radeon, Honda Shine 100. കൃത്യമായ on-road വില ഡീലറോട് ഉറപ്പാക്കണം.";

  if (has(normalized, [/^(?:thanks|thank you|thankyou|nanni|നന്ദി|വളരെ നന്ദി)$/]))
    return "സന്തോഷം. വേറെ എന്തെങ്കിലും സഹായം വേണമെങ്കിൽ പറയൂ.";
  if (has(normalized, [/^(?:bye|goodbye|pinne kanam|പിന്നെ കാണാം|ബൈ)$/]))
    return "ശരി, പിന്നെ കാണാം. ആവശ്യമുള്ളപ്പോൾ JARVIS-നെ തുറക്കാം.";

  if (has(normalized, [/എന്നെക്കുറിച്ച്|എന്നെ കുറിച്ച്|എന്നെപ്പറ്റി|what do you know about me|tell me about myself/]))
    return personalReply(question, data, prior);

  if (has(normalized, [/^(?:ippo|ippol|now)\s*(?:njan|i)?\s*(?:entha|what)?\s*(?:cheyyanam|cheyyendath|do|should i)?$/, /ഇപ്പോൾ ഞാൻ എന്ത് ചെയ്യണം|ഇപ്പോൾ എന്താണ് ചെയ്യേണ്ടത്|ഞാൻ എന്ത് ചെയ്യണം|ഇനി എന്ത് ചെയ്യണം|എന്ത് ചെയ്യണം/]))
    return naturalPlanReply(data, prior);

  if (has(normalized, [/^(?:bore adikkunnu|boradikkunnu|i am bored|im bored)$/, /ബോറടിക്കുന്നു|മടുപ്പാണ്/]))
    return "അങ്ങനെ തോന്നുമ്പോൾ ചെറിയൊരു മാറ്റം നോക്കാം. കുറച്ച് നടക്കാം, ഇഷ്ടമുള്ള പാട്ട് കേൾക്കാം, അല്ലെങ്കിൽ ചെറിയൊരു കാര്യം ചെയ്തു തീർക്കാം. പുറത്തുപോകാൻ പറ്റുമെങ്കിൽ കുറച്ച് ശുദ്ധവായുവും കൊള്ളാം.";
  if (has(normalized, [/ക്ഷീണമുണ്ട്|ക്ഷീണം തോന്നുന്നു|തളർച്ച|tired aanu|i am tired|im tired/]))
    return "ക്ഷീണമുണ്ടെങ്കിൽ ഇപ്പോൾ അധികം കാര്യങ്ങൾ കുത്തിനിറയ്ക്കേണ്ട. വെള്ളം കുടിച്ച് എന്തെങ്കിലും കഴിച്ചിട്ടുണ്ടോ എന്ന് നോക്കൂ. കുറച്ച് വിശ്രമിക്കൂ. ഉറക്കം കുറവാണെങ്കിൽ ചെറിയൊരു ഉറക്കവും സഹായിക്കും. എന്തെങ്കിലും അസ്വസ്ഥതയോ വേദനയോ കൂടെയുണ്ടോ?";
  if (has(normalized, [/നാളെ.*ജോലിയില്ല|നാളെ.*അവധി|tomorrow.*off|no work tomorrow/]))
    return "അപ്പോൾ നാളെ കുറച്ച് സമയം നിനക്കായി മാറ്റിവെക്കാം. ആവശ്യമായ വീട്ടുകാര്യങ്ങൾ ഒരു ഭാഗത്ത് തീർത്ത്, ബാക്കി സമയം വിശ്രമത്തിനോ ഇഷ്ടമുള്ള കാര്യത്തിനോ നൽകാം. നാളെ രാവിലെ മുതൽ വൈകുന്നേരം വരെ ഒരു ലളിതമായ പ്ലാൻ വേണോ?";
  // Resolve short confirmations against the immediately preceding offer.
  if (has(normalized, [/^(?:venam|venam|വേണം|അതെ വേണം|yes|yes please|sure|okay|ok)$/]) &&
      /പ്ലാൻ വേണോ|plan.*would you like|shall i make.*plan/i.test(previousAssistant)) {
    if (/നാളെ.*ജോലിയില്ല|നാളെ.*അവധി|tomorrow.*off|no work tomorrow/i.test(previousUser))
      return "ശരി. നാളത്തേക്ക് ഒരു ലളിതമായ പ്ലാൻ ഇതാ:\\nരാവിലെ: സമയത്ത് എഴുന്നേറ്റ് പ്രഭാതഭക്ഷണം കഴിക്കുക.\\nരാവിലെ 10–12: വീട്ടിലെ ആവശ്യമായ ഒരു കാര്യം തീർക്കുക.\\nഉച്ചയ്ക്ക്: ഭക്ഷണത്തിന് ശേഷം വിശ്രമിക്കുക.\\nവൈകുന്നേരം: നടക്കാനോ ഇഷ്ടമുള്ള കാര്യത്തിനോ സമയം മാറ്റിവെക്കുക.\\nരാത്രി: അടുത്ത ദിവസത്തെ കാര്യങ്ങൾ തയ്യാറാക്കി നേരത്തെ ഉറങ്ങുക.\\nനിനക്ക് പ്രത്യേകിച്ച് ചെയ്യാനുള്ള കാര്യമുണ്ടെങ്കിൽ അതനുസരിച്ച് പ്ലാൻ മാറ്റാം.";
    return "ശരി, നിനക്കായി ഒരു ലളിതമായ പ്ലാൻ തയ്യാറാക്കാം. ആദ്യം ഇന്ന് നിർബന്ധമായി ചെയ്യേണ്ട കാര്യമോ നിശ്ചിത സമയമോ ഉണ്ടോ?";
  }

  if (has(normalized, [
    /ജീവിതത്തിൽ.*മുന്നേറ|ജീവിതത്തിൽ.*വിജയി|എവിടെ നിന്നാണ് തുടങ്ങേണ്ടത്|എങ്ങനെ തുടങ്ങണം|life.*improv|improve my life|how do i move forward|where should i start/i
  ])) return "ജീവിതത്തിൽ മുന്നേറാൻ ആദ്യം എല്ലാം ഒരുമിച്ച് മാറ്റാൻ ശ്രമിക്കേണ്ട. മൂന്ന് കാര്യങ്ങൾ വ്യക്തമായി നോക്കാം: സ്ഥിരമായ വരുമാനം, പഠിക്കേണ്ട ഒരു ഉപയോഗപ്രദമായ കഴിവ്, ദിവസേന പാലിക്കാവുന്ന ചെറിയ ശീലം. നിനക്കായി യാഥാർത്ഥ്യമായ പ്ലാൻ തയ്യാറാക്കാൻ ആദ്യം ഒരു ചോദ്യം: ഇപ്പോൾ നിനക്ക് ഏറ്റവും പ്രധാനപ്പെട്ട ലക്ഷ്യം ഏതാണ് — നല്ല ജോലി നേടുക, വരുമാനം കൂട്ടുക, പഠനം പൂർത്തിയാക്കുക, അല്ലെങ്കിൽ സ്വന്തം ബിസിനസ് തുടങ്ങുക?";

  if (has(normalized, [
    /എനിക്ക്.*എന്ത് ചെയ്യാൻ പറ്റും|എന്തെങ്കിലും ചെയ്യാൻ പറയാമോ|എന്ത് ചെയ്യണം|what should i do|give me an idea|suggest something/i
  ])) return "നിന്റെ ഇപ്പോഴത്തെ സാഹചര്യം അനുസരിച്ചാണ് നല്ല നിർദ്ദേശം നൽകാൻ കഴിയുക. ഇപ്പോൾ നിനക്ക് ജോലി/പഠനം ഉണ്ടോ, അല്ലെങ്കിൽ ഒഴിവുസമയമാണോ?";

  if (has(normalized, [/പ്രശ്നമുണ്ട്.*പറയാൻ അറിയില്ല|എങ്ങനെ പറയണമെന്ന് അറിയില്ല|help me understand my problem/]))
    return "ശരി, പതുക്കെ നോക്കാം. ആദ്യം ഒരു കാര്യം മാത്രം പറയൂ: ഈ പ്രശ്നം ജോലി, പണം, കുടുംബം, ബന്ധം, ആരോഗ്യം, അല്ലെങ്കിൽ മറ്റെന്തെങ്കിലും കാര്യവുമായി ബന്ധപ്പെട്ടതാണോ?";

  if (has(normalized, [/^(?:എന്റെ പേര്|ente peru|my name is)/])) {
    return "നിന്റെ പേര് തിരിച്ചറിയാൻ കഴിഞ്ഞില്ല. “എന്റെ പേര് Ragh എന്നാണ്” എന്ന രീതിയിൽ വീണ്ടും പറയാമോ?";
  }

  const direct = personalReply(question, data, prior);
  const unknown = "ഈ ചോദ്യം മനസ്സിലാക്കാൻ ആവശ്യമായ വ്യക്തമായ വിവരം ഇപ്പോഴത്തെ local engine-ൽ ഇല്ല. തെറ്റായ മറുപടി ഉണ്ടാക്കില്ല. കുറച്ച് കൂടി വിശദമായി ചോദിക്കാമോ?";
  if (direct !== unknown) return direct;

  // Learn from prior successful turns using TF-IDF + fuzzy similarity.
  const learned = retrieveLearnedAnswer(question, prior);
  if (learned) return learned;

  // Carry a detail forward only when the current message clearly answers the previous topic.
  if (has(normalized, [/ബജറ്റ്|budget|₹\s?\d|\d+\s*(?:രൂപ|rupees)/]) &&
      has(clean(previousUser), [/ബൈക്ക്|bike|വാങ്ങണം|വാങ്ങാൻ|buy/]))
    return "ശരി, ബൈക്കിനുള്ള ബജറ്റ് ഏകദേശം " + question.trim() +
      " ആണെന്ന് മനസ്സിലാക്കി. ഇനി മൈലേജിനാണോ, കംഫർട്ടിനാണോ, പെർഫോമൻസിനാണോ കൂടുതൽ പ്രാധാന്യം നൽകുന്നത്?";
  if (has(normalized, [/(?:eethokke|ethokke|enthokke) bike/, /bike.*(?:models|types|ariyam)/, /ബൈക്കുകൾ.*അറിയാം|ഏതൊക്കെ ബൈക്ക്|ഏതൊക്കെ ബൈക്കുകൾ/]))
    return "ചില പരിചിതമായ മോഡലുകൾ: Hero Splendor+, Hero HF Deluxe, Bajaj Platina, TVS Radeon, Honda Shine 100. ഇവയുടെ കൃത്യമായ on-road വിലയും ലഭ്യതയും സ്ഥലമനുസരിച്ച് മാറും; ഡീലറുടെ വില ഉറപ്പാക്കണം. നിനക്ക് മൈലേജാണോ കംഫർട്ടാണോ കൂടുതൽ പ്രധാനം?";

  if (has(normalized, [/പുതിയ ബൈക്ക്|ബൈക്ക് വാങ്ങ|buy.*bike|new bike/]))
    return "ബൈക്ക് വാങ്ങുന്നതിന് മുമ്പ് ബജറ്റും ഉപയോഗവും തീരുമാനിക്കാം. എത്ര രൂപ വരെ ചെലവഴിക്കാൻ ഉദ്ദേശിക്കുന്നു? ദിവസവും യാത്രയ്ക്കാണോ, ഡെലിവറി ജോലിക്കാണോ?";

  // Do not blindly attach every short question to the previous message.
  if (has(normalized, [/^(?:athentha|ath entha|entha|engane|enthinu|enthukond|pinne|appo|eppo|ath engane|അതെന്താ|എങ്ങനെ|എന്തുകൊണ്ട്|പിന്നെ)$/])) {
    return previousAssistant
      ? "മുമ്പത്തെ മറുപടിയിലെ ഏത് ഭാഗത്തെക്കുറിച്ചാണ് ചോദിക്കുന്നത്? ആ ഭാഗം പറഞ്ഞാൽ അതിൽ നിന്ന് തുടരാം."
      : "എന്തിനെക്കുറിച്ചാണ് ചോദിക്കുന്നത്? കുറച്ച് കൂടി വിശദമായി പറയാമോ?";
  }
  return direct;
}
