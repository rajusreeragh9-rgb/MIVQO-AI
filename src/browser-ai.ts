// Browser-local language model powered by WebLLM (MIT-licensed PocketLLM approach).
// Model weights are downloaded once to the visitor's browser and run on their GPU.
type ChatMessage = { role: "system" | "user" | "assistant"; content: string };
type Progress = { progress?: number; text?: string };
type Engine = {
  chat: { completions: { create: (args: {
    messages: ChatMessage[]; stream: true; temperature: number; max_tokens?: number;
  }) => Promise<AsyncIterable<{ choices: Array<{ delta?: { content?: string } }> }>> } };
  interruptGenerate?: () => void;
};
type WebLLMModule = {
  prebuiltAppConfig: { model_list: Array<{ model_id: string }> };
  CreateMLCEngine: (modelId: string, options: {
    initProgressCallback?: (progress: Progress) => void;
  }) => Promise<Engine>;
};

export const LOCAL_MODEL_ID = "Llama-3.2-1B-Instruct-q4f16_1-MLC";
const WEBLLM_URL = "https://cdn.jsdelivr.net/npm/@mlc-ai/web-llm@0.2.79/+esm";

export class BrowserAI {
  private engine: Engine | null = null;
  private loading: Promise<void> | null = null;

  get ready() { return this.engine !== null; }
  get supported() { return typeof navigator !== "undefined" && "gpu" in navigator; }

  async init(onProgress?: (progress: number, message: string) => void) {
    if (this.engine) return;
    if (this.loading) return this.loading;
    this.loading = (async () => {
      if (!this.supported) {
        throw new Error("ഈ ബ്രൗസറിൽ WebGPU ലഭ്യമല്ല. ഏറ്റവും പുതിയ Chrome അല്ലെങ്കിൽ Edge ഉപയോഗിക്കുക.");
      }
      const gpuNavigator = navigator as Navigator & { gpu?: { requestAdapter: () => Promise<unknown> } };
      const adapter = await gpuNavigator.gpu?.requestAdapter();
      if (!adapter) throw new Error("ഈ ഉപകരണത്തിൽ WebGPU GPU ലഭിച്ചില്ല. GPU ഡ്രൈവർ/ബ്രൗസർ പരിശോധിക്കുക.");
      const webllm = await import(/* @vite-ignore */ WEBLLM_URL) as WebLLMModule;
      if (!webllm.prebuiltAppConfig.model_list.some(model => model.model_id === LOCAL_MODEL_ID)) {
        throw new Error("തിരഞ്ഞെടുത്ത AI മോഡൽ ഇപ്പോഴത്തെ WebLLM പതിപ്പിൽ ലഭ്യമല്ല.");
      }
      this.engine = await webllm.CreateMLCEngine(LOCAL_MODEL_ID, {
        initProgressCallback: (info) => onProgress?.(info.progress ?? 0, info.text ?? "മോഡൽ തയ്യാറാക്കുന്നു…")
      });
    })().catch(error => {
      this.loading = null;
      throw error;
    });
    return this.loading;
  }

  async generate(messages: ChatMessage[], onChunk?: (chunk: string) => void) {
    if (!this.engine) throw new Error("AI മോഡൽ ലോഡ് ചെയ്തിട്ടില്ല.");
    const stream = await this.engine.chat.completions.create({
      messages, stream: true, temperature: 0.65, max_tokens: 420
    });
    let answer = "";
    for await (const part of stream) {
      const chunk = part.choices[0]?.delta?.content ?? "";
      if (chunk) {
        answer += chunk;
        onChunk?.(chunk);
      }
    }
    return answer.trim();
  }

  stop() { this.engine?.interruptGenerate?.(); }
}
