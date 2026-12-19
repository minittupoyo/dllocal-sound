import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { Cover } from "./ui";
import { fmtTime, usePlayer } from "../lib/player";
import { parseSubtitle, type Cue } from "../lib/subtitle";

const rates = [0.75, 1, 1.25, 1.5, 2];

function Seek() {
  const { position, duration, seek } = usePlayer();
  const [drag, setDrag] = useState<number | null>(null);
  return (
    <div>
      <input type="range" className="w-full" min={0} max={duration || 1} step={0.5}
        value={drag ?? position}
        onChange={(e) => setDrag(Number(e.target.value))}
        onPointerUp={() => { if (drag != null) seek(drag); setDrag(null); }}
        onKeyUp={() => { if (drag != null) seek(drag); setDrag(null); }} />
      <div className="flex justify-between text-xs text-muted tabular-nums">
        <span>{fmtTime(drag ?? position)}</span><span>{fmtTime(duration)}</span>
      </div>
    </div>
  );
}

function Lyrics() {
  const { track, position } = usePlayer();
  const [cues, setCues] = useState<Cue[]>([]);
  const sub = track?.subtitle;
  useEffect(() => {
    setCues([]);
    if (!sub) return;
    let dead = false;
    fetch(sub.url).then((r) => r.text()).then((t) => !dead && setCues(parseSubtitle(t, sub.path))).catch(() => {});
    return () => { dead = true; };
  }, [sub]);
  const cur = useMemo(() => {
    let i = -1;
    for (let k = 0; k < cues.length && cues[k].start <= position; k++) i = k;
    return i;
  }, [cues, position]);
  if (!cues.length) return null;
  return (
    <div className="rounded-lg bg-surface p-3 text-center min-h-16">
      <div className="text-muted text-xs">{cues[cur - 1]?.text}</div>
      <div className="text-base my-1">{cues[cur]?.text ?? "…"}</div>
      <div className="text-muted text-xs">{cues[cur + 1]?.text}</div>
    </div>
  );
}

function Controls({ big = false }: { big?: boolean }) {
  const { playing, toggle, skip, prev, next } = usePlayer();
  const b = "px-3 py-2 text-muted hover:text-white";
  return (
    <div className="flex items-center justify-center gap-1">
      {big && <button className={b} onClick={prev}>⏮</button>}
      <button className={b} onClick={() => skip(-10)}>⏪{big && <small className="text-xs"> 10</small>}</button>
      <button onClick={toggle} className={`rounded-full bg-accent text-black ${big ? "size-14 text-2xl" : "size-10"}`}>
        {playing ? "❚❚" : "▶"}
      </button>
      <button className={b} onClick={() => skip(30)}>{big && <small className="text-xs">30 </small>}⏩</button>
      {big && <button className={b} onClick={next}>⏭</button>}
    </div>
  );
}

export function FullPlayer({ onClose }: { onClose: () => void }) {
  const { work, tracks, index, track, goto, rate, setRate } = usePlayer();
  if (!work || !track) return null;
  return (
    <div className="fixed inset-0 z-50 bg-bg flex flex-col overflow-y-auto">
      <div className="flex items-center justify-between p-3">
        <button onClick={onClose} className="px-3 py-1 text-xl">⌄</button>
        <Link to={`/works/${work.id}`} onClick={onClose} className="text-sm text-accent">作品ページ</Link>
      </div>
      <div className="mx-auto w-full max-w-md px-6 pb-8 flex flex-col gap-4">
        <Cover work={work} w={640} className="rounded-xl" />
        <div>
          <div className="font-semibold leading-snug">{track.name}</div>
          <div className="text-sm text-muted">{work.title}</div>
        </div>
        <Lyrics />
        <Seek />
        <Controls big />
        <div className="flex justify-center gap-2">
          {rates.map((r) => (
            <button key={r} onClick={() => setRate(r)}
              className={`rounded-full px-3 py-1 text-xs border ${r === rate ? "border-accent text-accent" : "border-line text-muted"}`}>{r}x</button>
          ))}
        </div>
        <ul className="border-t border-line">
          {tracks.map((t, i) => (
            <li key={t.path}>
              <button onClick={() => goto(i)}
                className={`w-full text-left py-2 text-sm border-b border-line ${i === index ? "text-accent" : ""}`}>
                {t.dir && <span className="block text-xs text-muted">{t.dir}</span>}{t.name}
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

export function MiniPlayer() {
  const { work, track, position, duration } = usePlayer();
  const [open, setOpen] = useState(false);
  if (!work || !track) return null;
  return (
    <>
      <div className="fixed inset-x-0 bottom-[calc(3.25rem+env(safe-area-inset-bottom))] z-40 bg-surface border-t border-line">
        <div className="h-0.5 bg-line"><div className="h-full bg-accent" style={{ width: `${duration ? (position / duration) * 100 : 0}%` }} /></div>
        <div className="flex items-center gap-3 px-3 py-2">
          <button onClick={() => setOpen(true)} className="flex min-w-0 flex-1 items-center gap-3 text-left">
            <Cover work={work} w={160} className="size-10 rounded shrink-0" />
            <span className="min-w-0">
              <span className="block truncate text-sm">{track.name}</span>
              <span className="block truncate text-xs text-muted">{work.title}</span>
            </span>
          </button>
          <Controls />
        </div>
      </div>
      {open && <FullPlayer onClose={() => setOpen(false)} />}
    </>
  );
}
