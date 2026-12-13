import { canonicalizeMessage, personalReply, type PersonalData } from "./local-ai";

type Turn = { role: "user" | "assistant"; content: string };

const clean = (value: string) => value.normalize("NFC").toLocaleLowerCase("en-IN").replace(/[?.,!،؛:]+/g, " ").replace(/\s+/g, " ").trim();
const has = (value: string, patterns: RegExp[]) => patterns.some(pattern => pattern.test(value));
const lastUserTurn = (history: Turn[]) => [...history].reverse().find(turn => turn.role === "user")?.content || "";
const lastAssistantTurn = (history: Turn[]) => [...history].reverse().find(turn => turn.role === "assistant")?.content || "";

const contextPatterns = [
  /\b(?:inn|innu|today|tomorrow|nale|naale|ഇന്ന്|നാളെ|ഇന്നലെ)\b/i,
  /\b(?:job|work|duty|class|college|school|meeting|appointment|യോലി|ജോലി|ഡ്യൂട്ടി|ക്ലാസ്|കോളേജ്|മീറ്റിംഗ്)\b/i,
  /(?:മണിക്ക്|മണിയ്ക്ക്|am|pm|\d{1,2}[:.]\d{2})/i
];

// Save meaningful plans and commitments as context, not as a one-off question template.
export function extractSituationFact(message: string): string | null {
  const value = message.trim().replace(/[.!?]+$/g, "");
  const normalized = clean(value);
  const hasTime = /\d{1,2}(?:[:.]\d{2})?\s*(?:am|pm)?|ഒന്നര|ഒന്നേകാൽ|പന്ത്രണ്ട്|പതിനൊന്ന്|പത്ത്|ഒമ്പത്|എട്ട്|ഏഴ്|ആറ്|അഞ്ച്|നാല്|മൂന്ന്|രണ്ട്|ഒന്ന്|\b(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)\b/i.test(normalized);
  const futureOrPlan = /\b(?:pokum|pokanam|povum|go|going|have to|need to|will|plan|varum|cheyyum|cheyyanam|ഉണ്ട്|പോകും|പോകണം|വരും|ചെയ്യും|ചെയ്യണം|പുറപ്പെടും|തുടങ്ങും)\b/i.test(normalized);
  const meaningful = contextPatterns.some(pattern => pattern.test(normalized)) || hasTime;
  if (meaningful && (futureOrPlan || hasTime) && value.length >= 8) return "സാഹചര്യം: " + value;
  return null;
}

function getRecentSituation(data: PersonalData, history: Turn[]): string {
  const fromMemory = [...(data.memories || [])].reverse().find(item => item.startsWith("സാഹചര്യം:"));
  const fromChat = [...history].reverse().find(turn => turn.role === "user" && extractSituationFact(turn.content));
  return fromChat ? fromChat.content : fromMemory?.replace(/^സാഹചര്യം:\s*/, "") || "";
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
    ഒന്ന്: 1, ഒരു: 1, രണ്ട്: 2, മൂന്ന്: 3, നാല്: 4, അഞ്ച്: 5, ആറ്: 6,
    ആറു: 6, ഏഴ്: 7, ഏഴു: 7, എട്ട്: 8, എട്ടു: 8, ഒമ്പത്: 9, പത്ത്: 10,
    പതിനൊന്ന്: 11, പന്ത്രണ്ട്: 12, one: 1, two: 2, three: 3, four: 4,
    five: 5, six: 6, seven: 7, eight: 8, nine: 9, ten: 10, eleven: 11, twelve: 12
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
        const timeLeft = minutes >= 60 ? Math.floor(minutes / 60) + " മണിക്കൂർ" + (minutes % 60 ? " " + (minutes % 60) + " മിനിറ്റ്" : "") : minutes + " മിനിറ്റ്";
        if (isWork) return "നീ ഇന്ന് " + clock.hour + " മണിക്ക് ജോലിക്ക് പോകുമെന്ന് പറഞ്ഞല്ലോ. അതുവരെ ഏകദേശം " + timeLeft + " സമയമുണ്ട്. ആദ്യം എന്തെങ്കിലും കഴിച്ചിട്ടുണ്ടെന്ന് ഉറപ്പാക്കൂ. പിന്നെ കുറച്ച് വിശ്രമിക്കാം, ആവശ്യമുള്ള സാധനങ്ങൾ തയ്യാറാക്കി വെക്കാം. സമയം ബാക്കിയുണ്ടെങ്കിൽ ഒരു കാപ്പിയും കുടിക്കാം. ജോലിക്ക് പോകുന്നതിന് തൊട്ടുമുമ്പ് തിരക്കാകാതിരിക്കാനാണ് ഇതൊക്കെ നേരത്തെ ചെയ്യുന്നത്.";
        return "നീ ഇന്ന് " + clock.hour + " മണിക്ക് ഒരു കാര്യം ചെയ്യാനുണ്ടെന്ന് പറഞ്ഞിരുന്നു. അതുവരെ ആവശ്യമായ കാര്യങ്ങൾ തയ്യാറാക്കി വെച്ച് കുറച്ച് വിശ്രമിക്കാം. വേണമെങ്കിൽ ആ കാര്യത്തിന് വേണ്ട ചെറിയൊരു തയ്യാറെടുപ്പ് ഇപ്പോൾ തന്നെ തുടങ്ങാം.";
      }
      if (isWork) return "നീ ഇന്ന് " + clock.hour + " മണിക്ക് ജോലിക്ക് പോകുമെന്ന് പറഞ്ഞിരുന്നു. സമയം കഴിഞ്ഞിട്ടുണ്ടെങ്കിൽ ജോലി തുടങ്ങിയോ, അതോ കഴിഞ്ഞോ? ഇപ്പോൾ അതനുസരിച്ച് അടുത്ത കാര്യം തീരുമാനിക്കാം.";
    }
    return "നീ മുമ്പ് പറഞ്ഞ കാര്യം ഞാൻ ശ്രദ്ധിക്കുന്നുണ്ട്: “" + situation + "”. അതനുസരിച്ച് നോക്കുമ്പോൾ, ഇപ്പോൾ അതിന് വേണ്ട തയ്യാറെടുപ്പ് ചെയ്യുകയോ കുറച്ച് വിശ്രമിക്കുകയോ ചെയ്യാം. വേറെ എന്തെങ്കിലും പ്ലാൻ ഉണ്ടെങ്കിൽ അതും ചേർത്ത് തീരുമാനിക്കാം.";
  }

  const unfinished = (data.reminders || []).filter(item => !item.done);
  if (unfinished.length) return "നിന്റെ Planner-ൽ " + unfinished.length + " കാര്യം ബാക്കിയുണ്ട്. അതിൽ സമയമായി കഴിഞ്ഞതോ അടുത്തതായി ചെയ്യേണ്ടതോ ആദ്യം നോക്കാം. ബാക്കി സമയം ഉണ്ടെങ്കിൽ ഭക്ഷണം കഴിച്ച് കുറച്ച് വിശ്രമിക്കാം.";
  const previous = lastUserTurn(history);
  if (/bore|borad|മടുപ്പ്|ബോറടി/i.test(previous)) return "ബോറടിക്കുകയാണെങ്കിൽ ചെറിയൊരു മാറ്റം നോക്കാം. ഇഷ്ടമുള്ള പാട്ട് കേൾക്കാം, കുറച്ച് നടക്കാം, അല്ലെങ്കിൽ നിനക്ക് താൽപര്യമുള്ള എന്തെങ്കിലും ചെയ്യാം. ഇപ്പോൾ വലിയൊരു കാര്യം തുടങ്ങേണ്ടതില്ല.";
  return "ആദ്യം ഇപ്പോൾ ചെയ്യേണ്ട നിർബന്ധമായ കാര്യമുണ്ടോ എന്ന് നോക്കാം. ഒന്നുമില്ലെങ്കിൽ വെള്ളം കുടിച്ച് എന്തെങ്കിലും കഴിക്കൂ; പിന്നെ കുറച്ച് വിശ്രമിക്കാം. സമയം ഉണ്ടെങ്കിൽ നിനക്ക് ഇഷ്ടമുള്ള കാര്യം ചെയ്യാം. ഇന്ന് നിനക്ക് എന്തെങ്കിലും ജോലി അല്ലെങ്കിൽ പ്ലാൻ ഉണ്ടെങ്കിൽ അതനുസരിച്ച് ഞാൻ കൂടുതൽ കൃത്യമായി പറയാം.";
}

export function conversationalReply(question: string, data: PersonalData, history: Turn[] = []): string {
  const q = canonicalizeMessage(question);
  const normalized = clean(q);
  const followUp = has(normalized, [
    /^(?:athentha|ath entha|entha|engane|enthinu|enthukond|pinne|appo|eppo|ath engane|അതെന്താ|എങ്ങനെ|എന്തുകൊണ്ട്|പിന്നെ)$/,
    /^(?:what about it|why|how so|then what|and then)$/
  ]);

  if (has(normalized, [/^(?:ippo|ippol|now)\s*(?:njan|i)?\s*(?:entha|what)?\s*(?:cheyyanam|cheyyendath|do|should i)?$/, /ഇപ്പോൾ ഞാൻ എന്ത് ചെയ്യണം|ഞാൻ എന്ത് ചെയ്യണം|ഇനി എന്ത് ചെയ്യണം|എന്ത് ചെയ്യണം/])) {
    return naturalPlanReply(data, history);
  }

  if (followUp) {
    const previous = lastAssistantTurn(history);
    if (previous) return "ഞാൻ പറഞ്ഞതിൽ ഏത് ഭാഗമാണ് ഉദ്ദേശിച്ചത്? അതിനെ കുറിച്ച് കുറച്ച് കൂടി വിശദീകരിക്കാം.";
  }

  if (has(normalized, [/^(?:bore adikkunnu|boradikkunnu|i am bored|im bored)$/, /ബോറടിക്കുന്നു|മടുപ്പാണ്/])) {
    return "അങ്ങനെ തോന്നുമ്പോൾ ഒരേ കാര്യം ചെയ്തുകൊണ്ടിരിക്കേണ്ട. കുറച്ച് വെള്ളം കുടിച്ച് എഴുന്നേറ്റ് നടക്കാം. പിന്നെ നിനക്ക് ഇഷ്ടമുള്ള പാട്ടോ വീഡിയോയോ കാണാം. ഇന്ന് എന്തെങ്കിലും ചെയ്യാനുണ്ടെങ്കിൽ അതും നോക്കാം.";
  }

  if (has(normalized, [/^(?:sughamalla|vishamamanu|tension aanu|mood off|sad aanu)$/, /സുഖമില്ല|വിഷമം|ടെൻഷൻ|മനസ്സിന് വിഷമം/])) {
    return "അത് ബുദ്ധിമുട്ടായിരിക്കാം. എന്താണ് സംഭവിച്ചതെന്ന് പറയാമോ? ഞാൻ കേൾക്കാം. ഉടനെ ഒരു പരിഹാരം പറയുന്നതിന് മുമ്പ് കാര്യം മനസ്സിലാക്കട്ടെ.";
  }

  const direct = personalReply(question, data, history);
  const unknown = "ഈ ചോദ്യം മനസ്സിലാക്കാൻ ആവശ്യമായ വ്യക്തമായ വിവരം ഇപ്പോഴത്തെ local engine-ൽ ഇല്ല. തെറ്റായ മറുപടി ഉണ്ടാക്കില്ല. കുറച്ച് കൂടി വിശദമായി ചോദിക്കാമോ?";
  if (direct !== unknown) return direct;

  // Use conversation context to handle short, natural follow-up messages.
  const previousUser = [...history].reverse().find(turn => turn.role === "user" && turn.content !== question)?.content;
  if (previousUser && normalized.length < 35) {
    return "നീ ഇപ്പോൾ ചോദിച്ചത് മുമ്പ് പറഞ്ഞ കാര്യവുമായി ബന്ധപ്പെട്ടതാണോ? “" + previousUser + "” എന്നതിനെ കുറിച്ചാണെങ്കിൽ, ഏത് ഭാഗമാണ് അറിയേണ്ടതെന്ന് പറഞ്ഞാൽ അതിൽ നിന്ന് തുടരാം.";
  }
  return "നീ ചോദിച്ചത് ഞാൻ ഭാഗികമായി മനസ്സിലാക്കി, പക്ഷേ ഉറപ്പില്ലാത്ത മറുപടി പറയാൻ ഞാൻ ആഗ്രഹിക്കുന്നില്ല. കുറച്ച് കൂടി വിശദമായി പറയാമോ? നിന്റെ വാക്കുകൾക്കൊപ്പം മുമ്പ് പറഞ്ഞ സാഹചര്യവും ചേർത്ത് മനസ്സിലാക്കാൻ ഞാൻ ശ്രമിക്കാം.";
}
