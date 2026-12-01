import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { Play, Square } from 'lucide-react';
import { useTranslation } from '../lib/i18n';
import { Book } from '../types';

interface ReaderHeroProps {
  onStopReading: (durationDetails: { durationInSeconds: number }) => void;
  books?: Book[];
}

export function ReaderHero({ onStopReading, books = [] }: ReaderHeroProps) {
  const { t } = useTranslation();
  const MAX_SESSION_SECONDS = 6 * 60 * 60; // 6-hour cap — silently discard stale timers

  const [isReading, setIsReading] = useState(() => {
    if (localStorage.getItem('biblioteka_isReading') !== 'true') return false;
    // If the stored start time is older than MAX_SESSION_SECONDS, treat session as abandoned
    const start = localStorage.getItem('biblioteka_readingStartTime');
    if (start) {
      const elapsed = Math.floor((Date.now() - parseInt(start, 10)) / 1000);
      if (elapsed > MAX_SESSION_SECONDS) {
        localStorage.removeItem('biblioteka_readingStartTime');
        localStorage.setItem('biblioteka_isReading', 'false');
        return false;
      }
    }
    return true;
  });

  const [seconds, setSeconds] = useState(() => {
    const start = localStorage.getItem('biblioteka_readingStartTime');
    if (start && localStorage.getItem('biblioteka_isReading') === 'true') {
      const startMs = parseInt(start, 10);
      if (!isNaN(startMs)) {
        const elapsed = Math.floor((Date.now() - startMs) / 1000);
        // Cap at MAX_SESSION_SECONDS so stale sessions don't show absurd durations
        return Math.min(elapsed, MAX_SESSION_SECONDS);
      }
    }
    return 0;
  });

  useEffect(() => {
    if (isReading) {
      if (!localStorage.getItem('biblioteka_readingStartTime')) {
        localStorage.setItem('biblioteka_readingStartTime', (Date.now() - (seconds * 1000)).toString());
      }
      localStorage.setItem('biblioteka_isReading', 'true');
    } else {
      localStorage.removeItem('biblioteka_readingStartTime');
      localStorage.setItem('biblioteka_isReading', 'false');
    }
  }, [isReading, seconds]);

  useEffect(() => {
    let interval: ReturnType<typeof setInterval>;
    if (isReading) {
      interval = setInterval(() => {
        setSeconds(s => s + 1);
      }, 1000);
    }
    return () => clearInterval(interval);
  }, [isReading]);

  const handleStart = () => {
    setIsReading(true);
    setSeconds(0);
  };

  const handleStop = () => {
    setIsReading(false);
    onStopReading({ durationInSeconds: seconds });
    setSeconds(0);
  };

  const formatTime = (totalSeconds: number) => {
    const h = Math.floor(totalSeconds / 3600);
    const m = Math.floor((totalSeconds % 3600) / 60);
    const s = totalSeconds % 60;
    
    if (h > 0) return `${h}h ${m}m ${s}s`;
    if (m > 0) return `${m}m ${s}s`;
    return `${s}s`;
  };

  // AMOLED style (owner's request, Nov 2026): one pastel card in the lead colour instead of the illustration.
  return (
    <div className="bg-primary text-on-primary rounded-[2rem] p-6 flex flex-col gap-4 relative overflow-hidden mt-6">
      <div>
        <p className="text-xs font-semibold tracking-[0.12em] uppercase opacity-70 mb-1">{t('readingTimeTitle')}</p>
        {isReading ? (
          <p className="text-5xl font-medium tracking-tight font-mono tabular-nums">{formatTime(seconds)}</p>
        ) : (
          <p className="text-[1.15rem] leading-snug">{t('readingTimeDescIdle')}</p>
        )}
        {isReading && <p className="text-[0.95rem] opacity-75 mt-1">{t('readingTimeDescReading')}</p>}
      </div>
      <div className="flex items-center gap-3 w-full">
        <AnimatePresence mode="wait">
          {!isReading ? (
            <motion.button
              key="start-btn"
              initial={{ opacity: 0, scale: 0.95 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.95 }}
              onClick={handleStart}
              className="bg-primary text-on-primary px-7 py-3.5 rounded-full font-medium active:scale-95 transition-transform flex items-center justify-center gap-3"
            >
              <Play className="w-5 h-5 fill-current" />
              {t('startReading')}
            </motion.button>
          ) : (
            <motion.button
              key="stop-btn"
              initial={{ opacity: 0, scale: 0.95 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.95 }}
              onClick={handleStop}
              className="bg-primary text-on-primary px-7 py-3.5 rounded-full font-medium active:scale-95 transition-transform flex items-center justify-center gap-3"
            >
              <Square className="w-5 h-5 fill-current" />
              {t('stopReading')}
            </motion.button>
          )}
        </AnimatePresence>
      </div>
    </div>
  );
}
