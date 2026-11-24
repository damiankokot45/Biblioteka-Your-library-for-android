import { Capacitor, registerPlugin } from '@capacitor/core';
import { Book } from '../types';

/**
 * Tells the owner's launcher what is being read ("Czytasz: ..."). Only the title, the author, the page and the time of
 * the last session of books on the "Reading" shelf go out — and only to the read-only provider of this app, which the
 * launcher (same signing key) may read. Nothing leaves the phone; in a browser this does nothing.
 */
interface GlanceBridgePlugin {
  publish(options: { books: { title: string; author: string; page: number; lastReadAt: number }[] }): Promise<void>;
}

const GlanceBridge = registerPlugin<GlanceBridgePlugin>('GlanceBridge');

export function readingForLauncher(books: Book[]) {
  return books
    .filter(b => b.status === 'READING')
    .map(b => ({ title: b.title, author: b.author, page: b.currentPage ?? 0, lastReadAt: b.lastReadAt ?? 0 }));
}

export function publishReading(books: Book[]) {
  if (!Capacitor.isNativePlatform()) return;
  GlanceBridge.publish({ books: readingForLauncher(books) }).catch(() => {});
}
