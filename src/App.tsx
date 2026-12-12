import { useEffect, useMemo, useRef, useState } from "react";
import type { FormEvent } from "react";
import { Activity, Archive, ArrowUp, AudioLines, Bot, Check, ChevronDown, Copy, ImagePlus, Menu, Mic, Moon, Plus, Search, Send, Settings, ShieldCheck, Sparkles, Sun, Trash2, Volume2, VolumeX, X } from "lucide-react";
import type { Session } from "@supabase/supabase-js";
import { supabase, supabaseConfigured } from "./lib/supabase";

type Chat = { id: string; title: string; updated_at: string };
type Message = { id: string; role: "user" | "assistant"; content: string; created_at?: string };
type SpeechRecognitionLike = { lang: string; continuous: boolean; interimResults: boolean; onresult: ((event: any) => void) | null; onerror: (() => void) | null; onend: (() => void) | null; start: () => void; stop: () => void };
declare global { interface Window { SpeechRecognition?: new () => SpeechRecognitionLike; webkitSpeechRecognition?: new () => SpeechRecognitionLike } }

const welcome: Message = { id: "welcome", role: "assistant", content: "നമസ്കാരം! ഞാൻ MIVQO AI ആണ്. Online AI ഉപയോഗിക്കാൻ sign in ചെയ്യുക. Free quota ലഭ്യമല്ലെങ്കിൽ മറുപടി നിർത്തും; paid API ഉപയോഗിക്കില്ല." };
const uid = () => crypto.randomUUID();

export default function App() {
  const [session, setSession] = useState<Session | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [authMessage, setAuthMessage] = useState("");
  const [authBusy, setAuthBusy] = useState(false);
  const [chats, setChats] = useState<Chat[]>([]);
  const [activeId, setActiveId] = useState<string | null>(null);
  const [messages, setMessages] = useState<Message[]>([welcome]);
  const [draft, setDraft] = useState("");
  const [busy, setBusy] = useState(false);
  const [drawer, setDrawer] = useState(false);
  const [dark, setDark] = useState(true);
  const [listening, setListening] = useState(false);
  const [speaking, setSpeaking] = useState(false);
  const [search, setSearch] = useState("");
  const [showMemories, setShowMemories] = useState(false);
  const [memories, setMemories] = useState<{id:string;content:string;category:string}[]>([]);
  const [attachment, setAttachment] = useState<File | null>(null);
  const [showSettings, setShowSettings] = useState(false);
  const [notice, setNotice] = useState("Online AI · sign in required · free tier only");
  const bottomRef = useRef<HTMLDivElement>(null);
  const fileRef = useRef<HTMLInputElement>(null);
  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);

  useEffect(() => {
    if (!supabase) { setAuthReady(true); return; }
    supabase.auth.getSession().then(({ data }) => { setSession(data.session); setAuthReady(true); });
    const { data } = supabase.auth.onAuthStateChange((_event, next) => setSession(next));
    return () => data.subscription.unsubscribe();
  }, []);

  useEffect(() => { if (session) { void loadChats(); void loadMemories(); } }, [session]);
  useEffect(() => { bottomRef.current?.scrollIntoView({ behavior: "smooth" }); }, [messages, busy]);
  const filteredChats = useMemo(() => chats.filter(c => c.title.toLowerCase().includes(search.toLowerCase())), [chats, search]);

  function authErrorMessage(message: string) {
    const value = message.toLowerCase();
    if (value.includes("rate limit") || value.includes("too many") || value.includes("44 seconds") || value.includes("over_email_send_rate_limit")) {
      return "വളരെ വേഗത്തിൽ പല ശ്രമങ്ങൾ നടത്തിയതിനാൽ Supabase താൽക്കാലികമായി തടഞ്ഞു. കുറച്ച് മിനിറ്റ് കാത്തിരുന്ന് ഒരിക്കൽ മാത്രം ശ്രമിക്കുക. ഇത് കോഡ് മാറ്റി മറികടക്കാൻ പാടില്ല.";
    }
    if (value.includes("email_address_not_authorized") || value.includes("email address not authorized")) {
      return "ഈ ഇമെയിലിലേക്ക് സ്ഥിരീകരണ മെയിൽ അയക്കാൻ Supabase default email അനുവദിക്കുന്നില്ല. Custom SMTP ക്രമീകരണം വേണം.";
    }
    if (value.includes("user already registered")) return "ഈ ഇമെയിലിൽ അക്കൗണ്ട് ഇതിനകം ഉണ്ടാകാം. Sign in ശ്രമിക്കുക.";
    if (value.includes("invalid login credentials")) return "ഇമെയിൽ അല്ലെങ്കിൽ പാസ്‌വേഡ് തെറ്റാണ്; അക്കൗണ്ട് സ്ഥിരീകരിച്ചിട്ടുണ്ടോ എന്നും പരിശോധിക്കുക.";
    return message;
  }
  async function authenticate(e: FormEvent) {
    e.preventDefault();
    if (!supabase || authBusy) return;
    setAuthBusy(true); setAuthMessage("Sign in പരിശോധിക്കുന്നു…");
    try {
      const result = await supabase.auth.signInWithPassword({ email: email.trim(), password });
      if (result.error) setAuthMessage(authErrorMessage(result.error.message));
      else { setAuthMessage("Sign in വിജയിച്ചു."); setShowSettings(false); }
    } catch (error) {
      setAuthMessage(authErrorMessage(error instanceof Error ? error.message : "Sign in പരാജയപ്പെട്ടു."));
    } finally { setAuthBusy(false); }
  }
  async function register() {
    if (!supabase || authBusy) return;
    if (!email.trim() || !/^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/.test(email.trim())) {
      setAuthMessage("ശരിയായ ഇമെയിൽ വിലാസം നൽകുക."); return;
    }
    if (password.length < 6) { setAuthMessage("പാസ്‌വേഡ് കുറഞ്ഞത് 6 അക്ഷരമെങ്കിലും വേണം."); return; }
    setAuthBusy(true); setAuthMessage("അക്കൗണ്ട് സൃഷ്ടിക്കുന്നു…");
    try {
      const result = await supabase.auth.signUp({ email: email.trim(), password });
      if (result.error) setAuthMessage(authErrorMessage(result.error.message));
      else if (result.data.session) { setAuthMessage("അക്കൗണ്ട് സൃഷ്ടിച്ചു; sign in ആയി."); setShowSettings(false); }
      else setAuthMessage("അക്കൗണ്ട് അപേക്ഷ ലഭിച്ചു. Email confirmation ആവശ്യപ്പെട്ടാൽ inbox/Spam പരിശോധിക്കുക. മെയിൽ ലഭിക്കാത്ത പക്ഷം Supabase SMTP ക്രമീകരണം വേണം.");
    } catch (error) {
      setAuthMessage(authErrorMessage(error instanceof Error ? error.message : "അക്കൗണ്ട് സൃഷ്ടിക്കാനായില്ല."));
    } finally { setAuthBusy(false); }
  }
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
  async function send(e?: FormEvent) {
    e?.preventDefault();
    const text = draft.trim();
    if ((!text && !attachment) || busy) return;
    if (!session || !supabase) {
      setNotice("Online AI ഉപയോഗിക്കാൻ ആദ്യം sign in ചെയ്യണം.");
      setShowSettings(true);
      return;
    }
    if (attachment) {
      setNotice("ഇപ്പോൾ text chat മാത്രമാണ് AI വിശകലനം ചെയ്യുന്നത്. Attachment private storage-ൽ മാത്രം save ചെയ്യാം; അതിന്റെ ഉള്ളടക്കം AI-ക്ക് ഇനിയും വായിക്കാനാവില്ല.");
    }
    setBusy(true);
    let conversationId = activeId;
    if (!conversationId) conversationId = await newChat();
    if (!conversationId) { setBusy(false); return; }

    const userMsg: Message = { id: uid(), role: "user", content: text || "ഫയൽ അറ്റാച്ച് ചെയ്തു" };
    setMessages(old => [...old, userMsg]);
    setDraft("");

    if (attachment) {
      const path = session.user.id + "/" + uid() + "-" + attachment.name.replace(/[^a-zA-Z0-9._-]/g, "_");
      const { error } = await supabase.storage.from("personal-files").upload(path, attachment);
      if (error) setNotice("Upload failed: " + error.message);
      else setNotice("ഫയൽ സ്വകാര്യ storage-ൽ save ചെയ്തു; അതിന്റെ ഉള്ളടക്കം ഇപ്പോൾ AI വായിക്കുന്നില്ല.");
    }
    setAttachment(null);
    await saveMessage(conversationId, "user", userMsg.content);

    try {
      const history = messages
        .filter(m => m.id !== "welcome")
        .slice(-12)
        .map(m => ({ role: m.role, content: m.content }));
      const { data, error } = await supabase.functions.invoke("mivqo-chat", {
        body: { message: text || "I uploaded a file, but do not claim to read it.", history }
      });
      if (error) throw error;
      if (!data || typeof data.answer !== "string" || !data.answer.trim()) {
        throw new Error(typeof data?.error === "string" ? data.error : "AI response was empty.");
      }
      const botMsg: Message = { id: uid(), role: "assistant", content: data.answer.trim() };
      setMessages(old => [...old, botMsg]);
      await saveMessage(conversationId!, "assistant", botMsg.content);
      setNotice("Online AI connected · free-tier quota only");
    } catch (err) {
      const detail = err instanceof Error ? err.message : "Unknown error";
      const friendly = detail.includes("429") || detail.toLowerCase().includes("quota")
        ? "Free AI quota/rate limit കഴിഞ്ഞു. കുറച്ച് കഴിഞ്ഞ് വീണ്ടും ശ്രമിക്കൂ. Paid API സ്വമേധയാ ഉപയോഗിക്കില്ല."
        : "AI-യുമായി ബന്ധപ്പെടാനായില്ല: " + detail;
      const botMsg: Message = { id: uid(), role: "assistant", content: friendly };
      setMessages(old => [...old, botMsg]);
      await saveMessage(conversationId!, "assistant", botMsg.content);
      setNotice("Online AI request failed");
    } finally {
      setBusy(false);
    }
  }
  async function deleteChat(id: string) {
    if (!supabase) return;
    await supabase.from("conversations").delete().eq("id", id);
    setChats(old => old.filter(c => c.id !== id));
    if (activeId === id) { setActiveId(null); setMessages([welcome]); }
  }
  async function loadMemories() {
    if (!supabase) return;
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
    if (!supabase) return;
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
  function speak(content: string) {
    if (!("speechSynthesis" in window)) { setNotice("ഈ device speech output പിന്തുണയ്ക്കുന്നില്ല."); return; }
    window.speechSynthesis.cancel(); const utterance = new SpeechSynthesisUtterance(content); utterance.lang = "ml-IN";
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
        {!filteredChats.length && <p className="muted small">{session ? "ഇതുവരെ chats ഇല്ല" : "Sign in ചെയ്താൽ history ഇവിടെ കാണാം"}</p>}
      </div>
      <div className="side-bottom">
        <button className="side-action" onClick={() => { setShowMemories(true); void loadMemories(); }}><Archive size={17}/> എന്റെ Memories</button>
        <button className="side-action" onClick={() => setShowSettings(true)}><Settings size={17}/> Settings</button>
        {session && <button className="side-action" onClick={() => supabase?.auth.signOut()}><X size={17}/> Sign out</button>}
        <div className="privacy"><ShieldCheck size={16}/><span>Private workspace<br/><small>Personal data protected by RLS</small></span></div>
      </div>
    </aside>
    {drawer && <button className="scrim" onClick={() => setDrawer(false)} aria-label="Close menu"/>}
    <main className="main">
      <header className="topbar"><div className="top-left"><button className="icon-btn menu-btn" onClick={() => setDrawer(true)}><Menu/></button><div><strong>Personal Assistant</strong><span className="status"><i/> {notice}</span></div></div><div className="top-actions"><button className="icon-btn" onClick={() => setDark(!dark)} title="Theme">{dark ? <Sun/> : <Moon/>}</button><div className="avatar">{session?.user.email?.[0]?.toUpperCase() ?? "R"}</div></div></header>
      {!session && <div className="auth-strip"><span>{supabaseConfigured ? "നിങ്ങളുടെ സ്വകാര്യ chat history ഉപയോഗിക്കാൻ sign in ചെയ്യുക." : "Supabase connection configure ചെയ്യുക."}</span><button onClick={() => setShowSettings(true)}>Connect account</button></div>}
      <section className="conversation">
        {messages.length <= 1 && <div className="hero"><div className="hero-orb"><Sparkles size={29}/></div><div className="eyebrow">YOUR PERSONAL AI COMPANION</div><h1>എന്താണ് ഇന്ന്<br/><span>ചെയ്തു തരേണ്ടത്?</span></h1><p>മലയാളത്തിൽ ചോദിക്കൂ. Manglish-ലും സംസാരിക്കാം.<br/>ചിന്തകൾ, പഠനം, പ്ലാനുകൾ, കോഡ് — എല്ലാത്തിനും ഒരിടം.</p><div className="suggestions"><button onClick={() => setDraft("എനിക്ക് ഒരു നല്ല daily routine തയ്യാറാക്കി തരാമോ?")}>✦ Daily routine തയ്യാറാക്കാം</button><button onClick={() => setDraft("ഈ code എളുപ്പത്തിൽ വിശദീകരിക്കൂ")}>⌘ Code വിശദീകരിക്കൂ</button><button onClick={() => setDraft("എന്റെ ഒരു project plan തയ്യാറാക്കണം")}>◈ Project plan തയ്യാറാക്കാം</button></div></div>}
        <div className="messages">{messages.filter(m => m.id !== "welcome" || messages.length === 1).map(m => <article key={m.id} className={"message " + m.role}><div className="message-avatar">{m.role === "assistant" ? <Sparkles size={16}/> : "R"}</div><div className="message-body"><div className="message-name">{m.role === "assistant" ? "MIVQO AI" : "You"}</div><div className="message-text">{m.content}</div><div className="message-tools"><button onClick={() => void copy(m.content)}><Copy size={14}/> Copy</button>{m.role === "assistant" && <button onClick={() => speak(m.content)}><Volume2 size={14}/> Listen</button>}</div></div></article>)}
          {busy && <div className="typing"><span/><span/><span/> MIVQO AI is thinking…</div>}<div ref={bottomRef}/></div>
      </section>
      <div className="composer-wrap"><form className="composer" onSubmit={send}><input ref={fileRef} type="file" accept="image/*,.pdf,.txt,.doc,.docx" hidden onChange={e => setAttachment(e.target.files?.[0] ?? null)}/>{attachment && <div className="attachment-chip">{attachment.name}<button type="button" onClick={() => setAttachment(null)}><X size={13}/></button></div>}<div className="composer-row"><button type="button" className="icon-btn attach" onClick={() => fileRef.current?.click()} title="Attach"><ImagePlus/></button><textarea value={draft} onChange={e => setDraft(e.target.value)} onKeyDown={e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); void send(); } }} placeholder="മലയാളത്തിലോ Manglish-ലോ ചോദിക്കൂ…" rows={1}/><button type="button" className={listening ? "icon-btn active-mic" : "icon-btn"} onClick={() => listening ? recognitionRef.current?.stop() : startVoice()} title="Voice input"><Mic/></button><button type="submit" className="send-btn" disabled={busy || (!draft.trim() && !attachment)}><ArrowUp size={19}/></button></div></form><div className="composer-note">MIVQO AI തെറ്റുകൾ വരുത്താം. പ്രധാനപ്പെട്ട കാര്യങ്ങൾ പരിശോധിക്കുക. · Free services only</div></div>
    </main>
    {showMemories && <div className="modal-backdrop" onClick={() => setShowMemories(false)}><section className="modal" onClick={e => e.stopPropagation()}><div className="modal-head"><h2>എന്റെ Memories</h2><button className="icon-btn" onClick={() => setShowMemories(false)}><X/></button></div><p className="muted">നിങ്ങൾ വ്യക്തമായി save ചെയ്ത വിവരങ്ങൾ മാത്രം.</p><button className="primary-btn" onClick={addMemory}><Plus size={16}/> Memory ചേർക്കുക</button>{memories.map(m => <div className="memory-row" key={m.id}><div><small>{m.category}</small><p>{m.content}</p></div><button className="tiny-icon" onClick={() => deleteMemory(m.id)}><Trash2 size={15}/></button></div>)}{!memories.length && <p className="muted">ഇതുവരെ memory save ചെയ്തിട്ടില്ല.</p>}</section></div>}
    {showSettings && <div className="modal-backdrop" onClick={() => setShowSettings(false)}><section className="modal" onClick={e => e.stopPropagation()}><div className="modal-head"><h2>Settings & Account</h2><button className="icon-btn" onClick={() => setShowSettings(false)}><X/></button></div><div className="setting-block"><ShieldCheck/><div><strong>Supabase connection</strong><p>{supabaseConfigured ? "Project URL, publishable key configured." : "Add the two VITE_SUPABASE values to .env.local."}</p></div></div>{!session && <form className="auth-form" onSubmit={authenticate}><input type="email" placeholder="Email" value={email} onChange={e => setEmail(e.target.value)} required/><input type="password" placeholder="Password (6+ characters)" value={password} onChange={e => setPassword(e.target.value)} minLength={6} required/><button className="primary-btn" type="submit" disabled={!supabaseConfigured || authBusy}>{authBusy ? "Please wait…" : "Sign in"}</button><button className="secondary-btn" type="button" onClick={register} disabled={!supabaseConfigured || authBusy}>{authBusy ? "Please wait…" : "Create account"}</button><p className="muted small">{authMessage}</p></form>}<div className="setting-block"><AudioLines/><div><strong>Voice support</strong><p>Browser speech APIs; Malayalam voice availability varies by device and browser.</p></div></div><div className="setting-block"><Activity/><div><strong>AI engine</strong><p>Online AI gateway deployed on Supabase. Sign in and send a test message to verify Gemini access. API key and free-tier availability are not yet verified. No paid fallback is enabled.</p></div></div></section></div>}
  </div>;
}
