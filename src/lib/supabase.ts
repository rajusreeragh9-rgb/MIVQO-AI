import { createClient } from "@supabase/supabase-js";

// Supabase publishable keys are designed for browser use.
// Database access is restricted by the Row Level Security policies in Supabase.
const url = import.meta.env.VITE_SUPABASE_URL as string | undefined;
const key = import.meta.env.VITE_SUPABASE_ANON_KEY as string | undefined;

export const supabaseConfigured = Boolean(url && key && !url.includes("YOUR_PROJECT"));
export const supabase = supabaseConfigured
  ? createClient(url!, key!, { auth: { persistSession: true, autoRefreshToken: true, detectSessionInUrl: true } })
  : null;
