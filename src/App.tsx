import { useEffect, useMemo, useRef, useState } from "react";
import type { FormEvent } from "react";
import { Activity, Archive, ArrowUp, AudioLines, Bot, Check, ChevronDown, Copy, ImagePlus, Menu, Mic, Moon, Plus, Search, Send, Settings, ShieldCheck, Sparkles, Sun, Trash2, Volume2, VolumeX, X } from "lucide-react";
import type { Session } from "@supabase/supabase-js";
import { supabase, supabaseConfigured, supabaseAnonKey } from "./lib/supabase";

type Chat = { id: string; title: string; updated_at: string };
type Message = { id: string; role: "user" | "assistant"; content: string; created_at?: string };
type SpeechRecognitionLike = { lang: string; continuous: boolean; interimResults: boolean; onresult: ((event: any) => void) | null; onerror: (() => void) | null; onend: (() => void) | null; start: () => void; stop: () => void };
declare global { interface Window { SpeechRecognition?: new () => SpeechRecognitionLike; webkitSpeechRecognition?: new () => SpeechRecognitionLike } }

const welcome: Message = { id: "welcome", role: "assistant", content: "നമസ്കാരം! ഞാൻ MIVQO AI ആണ്. അക്കൗണ്ടോ ഇമെയിലോ നൽകാതെ നേരിട്ട് സംസാരിക്കാം. എന്താണ് അറിയേണ്ടത്?" };
const uid = () => crypto.randomUUID();

export default function App() {
  const [session, setSession] = useState<Session | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [chats, setChats] = useState<Chat[]>([]);
  const [activeId, setActiveId] = useState<string | null>(null);
  const [messages, setMessages] = useState<Message[]>([welcome]);
  const [draft, setDraft] = useState("");
  const [busy, setBusy] = useState(false);
  const [drawer, setDrawer] = useState(false);
  const [dark, setDark] = useState(true);
  const [listening, setListening] = useState(false);
  const [speaking, setSpeaking] = useState(false);
  const [voiceMode, setVoiceMode] = useState(false);
  const voiceModeRef = useRef(false);
  const [search, setSearch] = useState("");
  const [showMemories, setShowMemories] = useState(false);
  const [memories, setMemories] = useState<{id:string;content:string;category:string}[]>([]);
  const [attachment, setAttachment] = useState<File | null>(null);
  const [showSettings, setShowSettings] = useState(false);
  const [notice, setNotice] = useState("Personal AI · അക്കൗണ്ട് ആവശ്യമില്ല");
  const bottomRef = useRef<HTMLDivElement>(null);
  const fileRef = useRef<HTMLInputElement>(null);
  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);
  const messagesRef = useRef(messages);
  const activeIdRef = useRef(activeId);
  const busyRef = useRef(busy);
  messagesRef.current = messages;
  activeIdRef.current = activeId;
  busyRef.current = busy;

  useEffect(() => {
    if (!supabase) {
      setNotice("Supabase connection configure ചെയ്തിട്ടില്ല.");
      setAuthReady(true);
      return;
    }
    let alive = true;
    const startAnonymousSession = async () => {
      try {
        const { data: current } = await supabase.auth.getSession();
        if (current.session) {
          if (alive) setSession(current.session);
        } else {
          const { data, error } = await supabase.auth.signInAnonymously();
          if (error) throw error;
          if (alive) setSession(data.session);
        }
      } catch (error) {
        if (alive) setNotice("Anonymous sign-in പ്രവർത്തിക്കുന്നില്ല. Supabase Dashboard → Authentication → Sign In / Providers → Anonymous Sign-Ins ON ചെയ്യുക.");
      } finally {
        if (alive) setAuthReady(true);
      }
    };
    void startAnonymousSession();
    const { data } = supabase.auth.onAuthStateChange((_event, next) => {
      if (alive) setSession(next);
    });
    return () => { alive = false; data.subscription.unsubscribe(); };
  }, []);

  useEffect(() => { if (session) { void loadChats(); void loadMemories(); } }, [session]);
  useEffect(() => { bottomRef.current?.scrollIntoView({ behavior: "smooth" }); }, [messages, busy]);
  const filteredChats = useMemo(() => chats.filter(c => c.title.toLowerCase().includes(search.toLowerCase())), [chats, search]);

  async function loadChats() {
    if (!supabase || !session) return;
    const { data, error } = await supabase.from("conversations").select("id,title,updated_at").order("updated_at", { ascending: false });
    if (!error && data) { setChats(data); if (!activeId && data[0]) await openChat(data[0].id); }
  }
  async function openChat(id: string) {
    if (!supabase || !session) return;
    setActiveId(id);
    const { data } = await supabase.from("messages").select("id,role,content,created_at").eq("conversation_id", id).order("created_at");
    setMessages((data as Message[] | null) ?? []);
    setDrawer(false);
  }
  async function newChat(): Promise<string | null> {
    if (!supabase || !session) { setActiveId(null); setMessages([welcome]); setDrawer(false); return null; }
    const { data, error } = await supabase.from("conversations").insert({ user_id: session.user.id, title: "പുതിയ സംഭാഷണം" }).select("id,title,updated_at").single();
    if (error || !data) { setNotice(error?.message ?? "Chat create failed"); return null; }
    setChats(old => [data, ...old]); setActiveId(data.id); setMessages([]); setDrawer(false); return data.id;
  }
  async function saveMessage(conversationId: string, role: "user" | "assistant", content: string) {
    if (!supabase || !session) return;
    const { error } = await supabase.from("messages").insert({ conversation_id: conversationId, user_id: session.user.id, role, content });
    if (error) setNotice("Message save failed: " + error.message);
    await supabase.from("conversations").update({ updated_at: new Date().toISOString() }).eq("id", conversationId);
    void loadChats();
  }
  async function send(e?: FormEvent, voiceText?: string) {
    e?.preventDefault();
    const text = (voiceText ?? draft).trim();
    if ((!text && !attachment) || busy) return;
    if (!session || !supabase) {
      setNotice("AI കണക്ഷൻ തയ്യാറായിട്ടില്ല. പേജ് refresh ചെയ്ത് വീണ്ടും ശ്രമിക്കുക.");
      return;
    }

    const fileToUpload = attachment;
    if (fileToUpload) {
      setNotice("ഫയൽ സ്വകാര്യ storage-ൽ upload ചെയ്യുന്നു; AI ഇപ്പോൾ text മാത്രമാണ് വിശകലനം ചെയ്യുന്നത്.");
    }
    setBusy(true);
    const userMsg: Message = { id: uid(), role: "user", content: text || "ഫയൽ അറ്റാച്ച് ചെയ്തു" };
    setMessages(old => [...old, userMsg]);
    setDraft("");
    setAttachment(null);

    const history = messagesRef.current
      .filter(m => m.id !== "welcome")
      .slice(-8)
      .map(m => ({ role: m.role, content: m.content }));

    let conversationId = activeIdRef.current;
    let conversationPromise: PromiseLike<string> | null = null;
    let userSavePromise: Promise<void> | null = null;
    const requestStarted = performance.now();

    try {
      const { data: authData } = await supabase.auth.getSession();
      const accessToken = authData.session?.access_token;
      if (!accessToken) throw new Error("Anonymous session expired. Refresh the page and try again.");

      // Start chat creation and file upload without holding up the AI request.
      if (!conversationId) {
        conversationPromise = (async (): Promise<string> => {
          const { data, error } = await supabase
            .from("conversations")
            .insert({ user_id: session.user.id, title: "പുതിയ സംഭാഷണം" })
            .select("id,title,updated_at")
            .single();
          if (error || !data) throw new Error(error?.message ?? "Chat create failed");
          setChats(old => [data, ...old.filter(chat => chat.id !== data.id)]);
          setActiveId(data.id);
          activeIdRef.current = data.id;
          return data.id as string;
        })();
      }

      if (fileToUpload) {
        const path = session.user.id + "/" + uid() + "-" + fileToUpload.name.replace(/[^a-zA-Z0-9._-]/g, "_");
        void supabase.storage.from("personal-files").upload(path, fileToUpload).then(({ error }) => {
          if (error) setNotice("Upload failed: " + error.message);
          else setNotice("ഫയൽ സ്വകാര്യ storage-ൽ save ചെയ്തു; അതിന്റെ ഉള്ളടക്കം ഇപ്പോൾ AI വായിക്കുന്നില്ല.");
        });
      }

      // Send to Gemini immediately; database writes happen alongside the AI request.
      const responsePromise = fetch("https://iuozfclcuzaurxghmfoc.supabase.co/functions/v1/mivqo-chat", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "apikey": supabaseAnonKey,
          "Authorization": `Bearer ${accessToken}`,
        },
        body: JSON.stringify({ message: text || "I uploaded a file, but do not claim to read it.", history }),
      });

      const response = await responsePromise;
      console.info("[MIVQO AI] Response headers:", Math.round(performance.now() - requestStarted), "ms");
      if (!response.ok) {
        const failure = await response.json().catch(() => ({}));
        throw new Error(typeof failure?.error === "string" ? failure.error : `AI request failed (${response.status}).`);
      }
      if (!response.body) throw new Error("Streaming is not available in this browser. Refresh and try again.");

      if (conversationPromise) conversationId = await conversationPromise;
      if (conversationId) userSavePromise = saveMessage(conversationId, "user", userMsg.content);

      const botId = uid();
      let answer = "";
      let buffer = "";
      let firstTokenLogged = false;
      const botMsg: Message = { id: botId, role: "assistant", content: "" };
      setMessages(old => [...old, botMsg]);
      const reader = response.body.getReader();
      const decoder = new TextDecoder();

      const consumeEvents = (chunk: string) => {
        buffer += chunk;
        const lines = buffer.split("\n");
        buffer = lines.pop() ?? "";
        for (const line of lines) {
          const trimmed = line.trim();
          if (!trimmed.startsWith("data:")) continue;
          const payloadText = trimmed.slice(5).trim();
          if (!payloadText || payloadText === "[DONE]") continue;
          const event = JSON.parse(payloadText);
          const piece = event?.candidates?.[0]?.content?.parts
            ?.map((part: { text?: string }) => typeof part.text === "string" ? part.text : "")
            .join("") ?? "";
          if (piece) {
            if (!firstTokenLogged) {
              firstTokenLogged = true;
              console.info("[MIVQO AI] First text token:", Math.round(performance.now() - requestStarted), "ms");
            }
            answer += piece;
            setMessages(old => old.map(m => m.id === botId ? { ...m, content: answer } : m));
          }
          const blocked = event?.promptFeedback?.blockReason;
          if (blocked && !answer) throw new Error(`AI request blocked: ${blocked}`);
        }
      };

      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        consumeEvents(decoder.decode(value, { stream: true }));
      }
      consumeEvents(decoder.decode() + "\n");
      if (!answer.trim()) throw new Error("AI returned an empty response. Please try again.");
      if (userSavePromise) await userSavePromise;
      if (conversationId) await saveMessage(conversationId, "assistant", answer.trim());
      setNotice("Online AI connected · streaming response · free-tier quota only");
      if (voiceModeRef.current) {
        busyRef.current = false;
        setBusy(false);
        speakVoiceReply(answer.trim());
      }
    } catch (err) {
      if (!conversationId && conversationPromise) {
        try { conversationId = await conversationPromise; } catch { /* chat creation error is reported below */ }
      }
      if (conversationId && !userSavePromise) userSavePromise = saveMessage(conversationId, "user", userMsg.content);
      const detail = err instanceof Error ? err.message : "Unknown error";
      const friendly = detail.includes("429") || detail.toLowerCase().includes("quota")
        ? "Free AI quota/rate limit കഴിഞ്ഞു. കുറച്ച് കഴിഞ്ഞ് വീണ്ടും ശ്രമിക്കൂ. Paid API സ്വമേധയാ ഉപയോഗിക്കില്ല."
        : "AI-യുമായി ബന്ധപ്പെടാനായില്ല: " + detail;
      const botMsg: Message = { id: uid(), role: "assistant", content: friendly };
      setMessages(old => {
        const last = old[old.length - 1];
        return last?.role === "assistant" && !last.content ? [...old.slice(0, -1), { ...last, content: friendly }] : [...old, botMsg];
      });
      if (userSavePromise) await userSavePromise;
      if (conversationId) void saveMessage(conversationId, "assistant", friendly);
      setNotice("Online AI request failed");
      if (voiceModeRef.current) {
        busyRef.current = false;
        setBusy(false);
        speakVoiceReply(friendly);
      }
    } finally {
      setBusy(false);
    }
  }
  async function deleteChat(id: string) {
    if (!supabase || !session) return;
    await supabase.from("conversations").delete().eq("id", id);
    setChats(old => old.filter(c => c.id !== id));
    if (activeId === id) { setActiveId(null); setMessages([welcome]); }
  }
  async function loadMemories() {
    if (!supabase || !session) return;
    const { data } = await supabase.from("memories").select("id,content,category").order("updated_at", { ascending: false });
    setMemories(data ?? []);
  }
  async function addMemory() {
    const content = window.prompt("ഓർമ്മിക്കേണ്ട വിവരം എഴുതുക");
    if (!content?.trim() || !supabase || !session) return;
    const { error } = await supabase.from("memories").insert({ user_id: session.user.id, content: content.trim(), category: "personal" });
    if (error) setNotice(error.message); else void loadMemories();
  }
  async function deleteMemory(id: string) {
    if (!supabase || !session) return;
    await supabase.from("memories").delete().eq("id", id); void loadMemories();
  }
  function startVoice() {
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) { setNotice("ഈ browser speech recognition പിന്തുണയ്ക്കുന്നില്ല. Chrome-ൽ ശ്രമിക്കുക."); return; }
    const rec = new Recognition(); rec.lang = "ml-IN"; rec.continuous = false; rec.interimResults = true;
    rec.onresult = (event) => { let value = ""; for (let i = 0; i < event.results.length; i++) value += event.results[i][0].transcript; setDraft(value); };
    rec.onerror = () => { setListening(false); setNotice("Voice input ലഭിച്ചില്ല. Microphone permission പരിശോധിക്കുക."); };
    rec.onend = () => setListening(false); recognitionRef.current = rec; setListening(true); rec.start();
  }
  function startVoiceConversationListening() {
    if (!voiceModeRef.current || busyRef.current) return;
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) {
      setNotice("ഈ browser-ൽ Voice Conversation പിന്തുണയില്ല. Chrome ഉപയോഗിക്കുക.");
      voiceModeRef.current = false;
      setVoiceMode(false);
      return;
    }
    const rec = new Recognition();
    rec.lang = "ml-IN";
    rec.continuous = false;
    rec.interimResults = true;
    let submitted = false;
    rec.onresult = (event) => {
      let transcript = "";
      for (let i = event.resultIndex; i < event.results.length; i++) {
        if (event.results[i].isFinal) transcript += event.results[i][0].transcript;
      }
      if (transcript.trim() && !submitted) {
        submitted = true;
        setListening(false);
        rec.stop();
        void send(undefined, transcript.trim());
      }
    };
    rec.onerror = () => {
      setListening(false);
      if (voiceModeRef.current) {
        setNotice("Voice input തടസ്സപ്പെട്ടു. Microphone permission, internet connection എന്നിവ പരിശോധിക്കുക.");
      }
    };
    rec.onend = () => {
      setListening(false);
      // Restart after silence, but never interrupt an AI reply or a submitted turn.
      if (!submitted && voiceModeRef.current) {
        window.setTimeout(() => {
          if (voiceModeRef.current && !busyRef.current && !speaking) startVoiceConversationListening();
        }, 700);
      }
    };
    recognitionRef.current = rec;
    setListening(true);
    try { rec.start(); } catch {
      setListening(false);
      voiceModeRef.current = false;
      setVoiceMode(false);
      setNotice("Voice input ആരംഭിക്കാനായില്ല. വീണ്ടും ശ്രമിക്കുക.");
    }
  }

  function getMalayalamVoice(): SpeechSynthesisVoice | null {
    const voices = window.speechSynthesis.getVoices();
    return voices.find(voice => voice.lang.toLowerCase() === "ml-in")
      ?? voices.find(voice => voice.lang.toLowerCase().startsWith("ml"))
      ?? null;
  }

  function prepareMalayalamSpeech(content: string): SpeechSynthesisUtterance {
    const utterance = new SpeechSynthesisUtterance(content);
    utterance.lang = "ml-IN";
    const malayalamVoice = getMalayalamVoice();
    if (malayalamVoice) utterance.voice = malayalamVoice;
    else setNotice("ഈ browser/device-ൽ Malayalam voice ലഭ്യമല്ല. ലഭ്യമായ ശബ്ദം ഉപയോഗിക്കുന്നു; Malayalam voice install ചെയ്താൽ ഉച്ചാരണം മെച്ചപ്പെടും.");
    utterance.rate = 0.9;
    utterance.pitch = 1;
    return utterance;
  }

  function speakVoiceReply(content: string) {
    if (!("speechSynthesis" in window)) {
      setNotice("ഈ device-ൽ ശബ്ദ മറുപടി പിന്തുണയ്ക്കുന്നില്ല.");
      voiceModeRef.current = false;
      setVoiceMode(false);
      return;
    }
    window.speechSynthesis.cancel();
    const utterance = prepareMalayalamSpeech(content);
    utterance.onstart = () => setSpeaking(true);
    utterance.onend = () => {
      setSpeaking(false);
      if (voiceModeRef.current) {
        window.setTimeout(() => {
          if (voiceModeRef.current && !busyRef.current) startVoiceConversationListening();
        }, 350);
      }
    };
    utterance.onerror = () => {
      setSpeaking(false);
      if (voiceModeRef.current) {
        window.setTimeout(() => {
          if (voiceModeRef.current && !busyRef.current) startVoiceConversationListening();
        }, 350);
      }
    };
    window.speechSynthesis.speak(utterance);
  }

  function toggleVoiceMode() {
    const next = !voiceModeRef.current;
    voiceModeRef.current = next;
    setVoiceMode(next);
    if (next) {
      setNotice("Voice Conversation ഓൺ · സംസാരിക്കൂ");
      startVoiceConversationListening();
    } else {
      recognitionRef.current?.stop();
      window.speechSynthesis?.cancel();
      setListening(false);
      setSpeaking(false);
      setNotice("Voice Conversation ഓഫ് ചെയ്തു");
    }
  }

  function speak(content: string) {
    if (!("speechSynthesis" in window)) { setNotice("ഈ device speech output പിന്തുണയ്ക്കുന്നില്ല."); return; }
    window.speechSynthesis.cancel(); const utterance = prepareMalayalamSpeech(content);
    utterance.onstart = () => setSpeaking(true); utterance.onend = () => setSpeaking(false); window.speechSynthesis.speak(utterance);
  }
  async function copy(text: string) { await navigator.clipboard.writeText(text); setNotice("Copied"); }

  if (!authReady) return <div className="loading">MIVQO AI</div>;
  return <div className={dark ? "app dark" : "app light"}>
    <aside className={drawer ? "sidebar open" : "sidebar"}>
      <div className="brand"><div className="brand-mark"><Sparkles size={19}/></div><div><strong>MIVQO AI</strong><small>PERSONAL INTELLIGENCE</small></div><button className="icon-btn mobile-close" onClick={() => setDrawer(false)}><X/></button></div>
      <button className="new-chat" onClick={newChat}><Plus size={17}/> പുതിയ Chat</button>
      <div className="side-search"><Search size={16}/><input placeholder="Chats തിരയുക" value={search} onChange={e => setSearch(e.target.value)}/></div>
      <div className="side-label">RECENT CONVERSATIONS</div>
      <div className="chat-list">{filteredChats.map(chat => <div key={chat.id} className={activeId === chat.id ? "chat-item active" : "chat-item"}><button onClick={() => openChat(chat.id)}>{chat.title}</button><button className="tiny-icon" onClick={() => deleteChat(chat.id)} aria-label="Delete chat"><Trash2 size={14}/></button></div>)}
        {!filteredChats.length && <p className="muted small">ഇതുവരെ chats ഇല്ല</p>}
      </div>
      <div className="side-bottom">
        <button className="side-action" onClick={() => { setShowMemories(true); void loadMemories(); }}><Archive size={17}/> എന്റെ Memories</button>
        <button className="side-action" onClick={() => setShowSettings(true)}><Settings size={17}/> Settings</button>
        <div className="privacy"><ShieldCheck size={16}/><span>Private workspace<br/><small>Anonymous session · RLS protected</small></span></div>
      </div>
    </aside>
    {drawer && <button className="scrim" onClick={() => setDrawer(false)} aria-label="Close menu"/>}
    <main className="main">
      <header className="topbar"><div className="top-left"><button className="icon-btn menu-btn" onClick={() => setDrawer(true)}><Menu/></button><div><strong>Personal Assistant</strong><span className="status"><i/> {notice}</span></div></div><div className="top-actions"><button className="icon-btn" onClick={() => setDark(!dark)} title="Theme">{dark ? <Sun/> : <Moon/>}</button><div className="avatar">R</div></div></header>
      <section className="conversation">
        {messages.length <= 1 && <div className="hero"><div className="hero-orb"><Sparkles size={29}/></div><div className="eyebrow">YOUR PERSONAL AI COMPANION</div><h1>എന്താണ് ഇന്ന്<br/><span>ചെയ്തു തരേണ്ടത്?</span></h1><p>മലയാളത്തിൽ ചോദിക്കൂ. Manglish-ലും സംസാരിക്കാം.<br/>ചിന്തകൾ, പഠനം, പ്ലാനുകൾ, കോഡ് — എല്ലാത്തിനും ഒരിടം.</p><div className="suggestions"><button onClick={() => setDraft("എനിക്ക് ഒരു നല്ല daily routine തയ്യാറാക്കി തരാമോ?")}>✦ Daily routine തയ്യാറാക്കാം</button><button onClick={() => setDraft("ഈ code എളുപ്പത്തിൽ വിശദീകരിക്കൂ")}>⌘ Code വിശദീകരിക്കൂ</button><button onClick={() => setDraft("എന്റെ ഒരു project plan തയ്യാറാക്കണം")}>◈ Project plan തയ്യാറാക്കാം</button></div></div>}
        <div className="messages">{messages.filter(m => m.id !== "welcome" || messages.length === 1).map(m => <article key={m.id} className={"message " + m.role}><div className="message-avatar">{m.role === "assistant" ? <Sparkles size={16}/> : "R"}</div><div className="message-body"><div className="message-name">{m.role === "assistant" ? "MIVQO AI" : "You"}</div><div className="message-text">{m.content}</div><div className="message-tools"><button onClick={() => void copy(m.content)}><Copy size={14}/> Copy</button>{m.role === "assistant" && <button onClick={() => speak(m.content)}><Volume2 size={14}/> Listen</button>}</div></div></article>)}
          {busy && <div className="typing"><span/><span/><span/> MIVQO AI is thinking…</div>}<div ref={bottomRef}/></div>
      </section>
      <div className="composer-wrap">{voiceMode && <div className="composer-note" style={{ paddingBottom: 8, color: "#36b879" }}>{speaking ? "MIVQO AI സംസാരിക്കുന്നു…" : listening ? "കേൾക്കുന്നു… ഇപ്പോൾ സംസാരിക്കൂ" : busy ? "മറുപടി തയ്യാറാക്കുന്നു…" : "Voice Conversation സജീവമാണ്"}</div>}<form className="composer" onSubmit={send}><input ref={fileRef} type="file" accept="image/*,.pdf,.txt,.doc,.docx" hidden onChange={e => setAttachment(e.target.files?.[0] ?? null)}/>{attachment && <div className="attachment-chip">{attachment.name}<button type="button" onClick={() => setAttachment(null)}><X size={13}/></button></div>}<div className="composer-row"><button type="button" className="icon-btn attach" onClick={() => fileRef.current?.click()} title="Attach"><ImagePlus/></button><textarea value={draft} onChange={e => setDraft(e.target.value)} onKeyDown={e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); void send(); } }} placeholder="മലയാളത്തിലോ Manglish-ലോ ചോദിക്കൂ…" rows={1}/><button type="button" className={voiceMode ? "icon-btn active-mic" : "icon-btn"} onClick={toggleVoiceMode} title="Voice Conversation"><AudioLines/></button><button type="button" className={listening ? "icon-btn active-mic" : "icon-btn"} onClick={() => listening ? recognitionRef.current?.stop() : startVoice()} title="Voice input"><Mic/></button><button type="submit" className="send-btn" disabled={busy || (!draft.trim() && !attachment)}><ArrowUp size={19}/></button></div></form><div className="composer-note">MIVQO AI തെറ്റുകൾ വരുത്താം. പ്രധാനപ്പെട്ട കാര്യങ്ങൾ പരിശോധിക്കുക. · Free services only</div></div>
    </main>
    {showMemories && <div className="modal-backdrop" onClick={() => setShowMemories(false)}><section className="modal" onClick={e => e.stopPropagation()}><div className="modal-head"><h2>എന്റെ Memories</h2><button className="icon-btn" onClick={() => setShowMemories(false)}><X/></button></div><p className="muted">നിങ്ങൾ വ്യക്തമായി save ചെയ്ത വിവരങ്ങൾ മാത്രം.</p><button className="primary-btn" onClick={addMemory}><Plus size={16}/> Memory ചേർക്കുക</button>{memories.map(m => <div className="memory-row" key={m.id}><div><small>{m.category}</small><p>{m.content}</p></div><button className="tiny-icon" onClick={() => deleteMemory(m.id)}><Trash2 size={15}/></button></div>)}{!memories.length && <p className="muted">ഇതുവരെ memory save ചെയ്തിട്ടില്ല.</p>}</section></div>}
    {showSettings && <div className="modal-backdrop" onClick={() => setShowSettings(false)}><section className="modal" onClick={e => e.stopPropagation()}><div className="modal-head"><h2>Settings & Account</h2><button className="icon-btn" onClick={() => setShowSettings(false)}><X/></button></div><div className="setting-block"><ShieldCheck/><div><strong>Supabase connection</strong><p>{supabaseConfigured ? "Project URL, publishable key configured." : "Add the two VITE_SUPABASE values to .env.local."}</p></div></div><p className="muted small">ഇമെയിൽ, പാസ്‌വേഡ്, അക്കൗണ്ട് ഒന്നും ആവശ്യമില്ല. Supabase Dashboard → Authentication → Sign In / Providers → Anonymous Sign-Ins ON ആയിരിക്കണം. അതിനുശേഷം ആപ്പ് തുറക്കുമ്പോൾ സ്വകാര്യ സെഷൻ സ്വയം ആരംഭിക്കും.</p><div className="setting-block"><AudioLines/><div><strong>Voice support</strong><p>Browser speech APIs; Malayalam voice availability varies by device and browser.</p></div></div><div className="setting-block"><Activity/><div><strong>AI engine</strong><p>Online AI gateway deployed on Supabase. Anonymous session ഉപയോഗിച്ച് പ്രവർത്തിക്കുന്നു. Gemini API key, free-tier availability എന്നിവ ഇനിയും പരിശോധിക്കണം. Paid fallback enabled അല്ല.</p></div></div></section></div>}
  </div>;
}
