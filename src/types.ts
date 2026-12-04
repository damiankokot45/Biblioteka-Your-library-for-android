export type BookStatus = 'TO_READ' | 'READING' | 'READ';

export interface Book {
  id: string;
  title: string;
  author: string;
  status: BookStatus;
  rating?: number; // 1-5
  notes?: string;
  addedAt: number;
  finishedAt?: number;
  coverImage?: string; // URL or base64
  isbn?: string;
  currentPage?: number;
  /** When the last reading session ended (ms) — shown by the owner's launcher ("poczytaj dziś"). */
  lastReadAt?: number;
}

export type AppThemeMode = 'light' | 'dark' | 'system';
export type AppColorTheme = string; // Hex color string
export type Language = 'en' | 'pl' | 'fr' | 'de' | 'es' | 'hu' | 'ro' | 'cs' | 'fi' | 'sv' | 'no' | 'da' | 'nl' | 'lb' | 'pt' | 'it' | 'hr' | 'sk' | 'et' | 'lv' | 'lt' | 'bg' | 'tr' | 'ko' | 'ja' | 'is' | 'kl' | 'sl' | 'el';

export interface UserSettings {
  themeMode: AppThemeMode;
  colorTheme: AppColorTheme;
  language: Language;
  /** Material You (4 Dec 2026): colours from the wallpaper. Missing = on (an old saved setting gets it too). */
  wallpaperColors?: boolean;
}
