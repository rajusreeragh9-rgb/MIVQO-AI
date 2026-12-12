import { createClient } from "@supabase/supabase-js";

// A Supabase publishable key is intended for browser applications.
// It is not a service-role secret. RLS policies protect all user data.
const url = (import.meta.env.VITE_SUPABASE_URL as string | undefined) || "https://iuozfclcuzaurxghmfoc.supabase.co";
const key = (import.meta.env.VITE_SUPABASE_ANON_KEY as string | undefined) || "sb_publishable_mrt4Eax28ml4T6ltcugaLA_uBESTNiT";

export const supabaseConfigured = Boolean(url && key);
export const supabaseAnonKey = key;
export const supabase = createClient(url, key, {
  auth: { persistSession: true, autoRefreshToken: true, detectSessionInUrl: true }
});
