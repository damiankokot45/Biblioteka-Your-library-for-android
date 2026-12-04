import { Capacitor, registerPlugin } from '@capacitor/core';

/**
 * Material You: the accent colour Android took from the wallpaper (Android 12+). Only a colour comes in; nothing goes out.
 * In a browser (and on older Androids) there is none, and the app keeps its black-and-white "Papier".
 */
interface SystemColorsPlugin {
  accent(): Promise<{ available: boolean; seed?: string }>;
}

const SystemColors = registerPlugin<SystemColorsPlugin>('SystemColors');

export async function systemSeed(): Promise<string | null> {
  if (!Capacitor.isNativePlatform()) return null;
  try {
    const r = await SystemColors.accent();
    return r.available && r.seed && /^#[0-9a-fA-F]{6}$/.test(r.seed) ? r.seed : null;
  } catch {
    return null;
  }
}
