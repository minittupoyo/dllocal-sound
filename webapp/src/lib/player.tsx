import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { api, coverUrl, type Track, type Work } from "./api";

interface PlayerState {
  work: Work | null;
  tracks: Track[];
  index: number;
  playing: boolean;
  position: number;
  duration: number;
  rate: number;
}

interface PlayerApi extends PlayerState {
  track: Track | null;
  play: (work: Work, path?: string) => Promise<void>;
  toggle: () => void;
  seek: (t: number) => void;
  skip: (d: number) => void;
  goto: (i: number) => void;
  next: () => void;
  prev: () => void;
  setRate: (r: number) => void;
}

const Ctx = createContext<PlayerApi | null>(null);
export const usePlayer = () => {
  const v = useContext(Ctx);
  if (!v) throw new Error("PlayerProvider missing");
  return v;
};

const empty: PlayerState = { work: null, tracks: [], index: 0, playing: false, position: 0, duration: 0, rate: 1 };

export function PlayerProvider({ children }: { children: ReactNode }) {
  const audio = useRef<HTMLAudioElement>(null);
  const [s, setS] = useState<PlayerState>(() => ({
    ...empty,
    rate: Number(localStorage.getItem("rate")) || 1,
  }));
  const ref = useRef(s);
  ref.current = s;
  const pendingSeek = useRef(0);
  const lastSaved = useRef(0);

  const save = useCallback(() => {
    const { work, tracks, index } = ref.current;
    const a = audio.current;
    const t = tracks[index];
    if (!work || !t || !a || !isFinite(a.currentTime)) return;
    api.saveProgress(work.id, {
      path: t.path,
      position: a.currentTime,
      duration: isFinite(a.duration) ? a.duration : undefined,
      updated_at: new Date().toISOString(),
    }).catch(() => {});
    lastSaved.current = Date.now();
  }, []);

  const load = useCallback((i: number, at = 0) => {
    const a = audio.current;
    const t = ref.current.tracks[i];
    if (!a || !t) return;
    pendingSeek.current = at;
    a.src = t.url;
    a.playbackRate = ref.current.rate;
    a.play().catch(() => {});
    setS((p) => ({ ...p, index: i, position: at, duration: 0 }));
  }, []);

  const play = useCallback(async (work: Work, path?: string) => {
    if (ref.current.work?.id === work.id && !path) {
      audio.current?.play().catch(() => {});
      return;
    }
    save();
    const [tracks, prog] = await Promise.all([api.tracks(work.id), api.workProgress(work.id)]);
    if (!tracks.length) return;
    ref.current = { ...ref.current, work, tracks };
    setS((p) => ({ ...p, work, tracks }));
    const i = Math.max(0, tracks.findIndex((t) => t.path === (path ?? prog.last?.path)));
    const saved = prog.tracks.find((p) => p.path === tracks[i].path);
    const at = !path || saved ? (saved && (!saved.duration || saved.position < saved.duration - 3) ? saved.position : 0) : 0;
    load(i, at);
  }, [load, save]);

  const toggle = useCallback(() => {
    const a = audio.current;
    if (!a || !a.src) return;
    if (a.paused) a.play().catch(() => {}); else a.pause();
  }, []);
  const seek = useCallback((t: number) => {
    const a = audio.current;
    if (a) { a.currentTime = Math.max(0, t); setS((p) => ({ ...p, position: a.currentTime })); }
  }, []);
  const skip = useCallback((d: number) => seek((audio.current?.currentTime ?? 0) + d), [seek]);
  const goto = useCallback((i: number) => { save(); load(i); }, [load, save]);
  const next = useCallback(() => {
    const { index, tracks } = ref.current;
    if (index + 1 < tracks.length) goto(index + 1);
  }, [goto]);
  const prev = useCallback(() => {
    const a = audio.current;
    if (a && a.currentTime > 3) seek(0); else if (ref.current.index > 0) goto(ref.current.index - 1);
  }, [goto, seek]);
  const setRate = useCallback((r: number) => {
    localStorage.setItem("rate", String(r));
    if (audio.current) audio.current.playbackRate = r;
    setS((p) => ({ ...p, rate: r }));
  }, []);

  useEffect(() => {
    const a = audio.current!;
    const on = {
      play: () => setS((p) => ({ ...p, playing: true })),
      pause: () => { setS((p) => ({ ...p, playing: false })); save(); },
      loadedmetadata: () => {
        if (pendingSeek.current > 0) a.currentTime = pendingSeek.current;
        pendingSeek.current = 0;
        setS((p) => ({ ...p, duration: a.duration }));
      },
      durationchange: () => setS((p) => ({ ...p, duration: isFinite(a.duration) ? a.duration : 0 })),
      timeupdate: () => {
        setS((p) => ({ ...p, position: a.currentTime }));
        if (Date.now() - lastSaved.current > 10000 && !a.paused) save();
      },
      ended: () => {
        save();
        const { index, tracks } = ref.current;
        if (index + 1 < tracks.length) load(index + 1);
      },
    };
    for (const [k, f] of Object.entries(on)) a.addEventListener(k, f);
    const unload = () => save();
    window.addEventListener("pagehide", unload);
    return () => {
      for (const [k, f] of Object.entries(on)) a.removeEventListener(k, f);
      window.removeEventListener("pagehide", unload);
    };
  }, [load, save]);

  const track = s.tracks[s.index] ?? null;

  useEffect(() => {
    if (!("mediaSession" in navigator) || !s.work || !track) return;
    navigator.mediaSession.metadata = new MediaMetadata({
      title: track.name,
      artist: s.work.maker ?? "",
      album: s.work.title,
      artwork: s.work.cover_url ? [{ src: coverUrl(s.work.id, 640), sizes: "640x640", type: "image/jpeg" }] : [],
    });
  }, [s.work, track]);

  useEffect(() => {
    if (!("mediaSession" in navigator)) return;
    const h: [MediaSessionAction, MediaSessionActionHandler][] = [
      ["play", toggle], ["pause", toggle], ["previoustrack", prev], ["nexttrack", next],
      ["seekbackward", () => skip(-10)], ["seekforward", () => skip(30)],
      ["seekto", (d) => d.seekTime != null && seek(d.seekTime)],
    ];
    for (const [k, f] of h) try { navigator.mediaSession.setActionHandler(k, f); } catch { /* unsupported */ }
  }, [toggle, prev, next, skip, seek]);

  const value = useMemo<PlayerApi>(
    () => ({ ...s, track, play, toggle, seek, skip, goto, next, prev, setRate }),
    [s, track, play, toggle, seek, skip, goto, next, prev, setRate],
  );

  return (
    <Ctx.Provider value={value}>
      {children}
      <audio ref={audio} preload="auto" />
    </Ctx.Provider>
  );
}

export const fmtTime = (t: number) => {
  if (!isFinite(t) || t < 0) t = 0;
  const h = Math.floor(t / 3600), m = Math.floor((t % 3600) / 60), s = Math.floor(t % 60);
  const mm = String(m).padStart(h ? 2 : 1, "0"), ss = String(s).padStart(2, "0");
  return h ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
};
