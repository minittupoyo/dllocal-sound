import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { api, roleLabel, statusLabel, type Collection, type Progress, type Status, type Track, type WorkDetail } from "../lib/api";
import { Chip, Cover, Spinner, Stars } from "../components/ui";
import { fmtTime, usePlayer } from "../lib/player";

export default function WorkPage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const player = usePlayer();
  const [work, setWork] = useState<WorkDetail | null>(null);
  const [tracks, setTracks] = useState<Track[]>([]);
  const [prog, setProg] = useState<Record<string, Progress>>({});
  const [cols, setCols] = useState<Collection[]>([]);
  const [error, setError] = useState("");

  useEffect(() => {
    setWork(null);
    api.work(id).then(setWork).catch((e) => setError(e.message));
    api.tracks(id).then(setTracks).catch(() => {});
    api.workProgress(id).then((r) => setProg(Object.fromEntries(r.tracks.map((t) => [t.path, t])))).catch(() => {});
    api.collections().then(setCols).catch(() => {});
  }, [id]);

  if (error) return <p className="p-4 text-red-400">{error}</p>;
  if (!work) return <Spinner />;

  const patch = (s: Parameters<typeof api.setState>[1]) =>
    api.setState(id, s).then((w) => setWork((p) => p && { ...p, ...w }));
  const inCol = (cid: number) => work.collection_ids.includes(cid);
  const toggleCol = async (cid: number) => {
    if (inCol(cid)) await api.removeFromCollection(cid, id); else await api.addToCollection(cid, id);
    setWork((p) => p && { ...p, collection_ids: inCol(cid) ? p.collection_ids.filter((x) => x !== cid) : [...p.collection_ids, cid] });
  };

  let lastDir: string | null = null;
  return (
    <div className="p-3">
      <button onClick={() => nav(-1)} className="mb-3 text-sm text-muted">← 戻る</button>
      <div className="flex flex-col gap-4 sm:flex-row">
        <Cover work={work} w={640} className="w-full max-w-xs shrink-0 self-center rounded-xl sm:self-start" />
        <div className="min-w-0 flex-1 space-y-3">
          <h1 className="text-lg font-semibold leading-snug">{work.title}</h1>
          <div className="text-sm">
            {work.maker && <span className="text-accent">{work.maker}</span>}
            <span className="ml-2 text-muted">{[work.product_id, work.release_date, work.work_type, work.age].filter(Boolean).join(" · ")}</span>
          </div>
          {Object.entries(work.creators).map(([role, names]) => (
            <div key={role} className="text-sm"><span className="text-muted">{roleLabel[role] ?? role}: </span>{names.join(", ")}</div>
          ))}
          <div className="flex flex-wrap gap-1.5">{work.genres.map((g) => <Chip key={g}>{g}</Chip>)}</div>
          <div className="flex flex-wrap items-center gap-3">
            <button onClick={() => player.play(work)} className="rounded-full bg-accent px-6 py-2 font-medium text-black">▶ 再生</button>
            <button onClick={() => patch({ favorite: !work.favorite })}
              className={`text-2xl ${work.favorite ? "text-red-400" : "text-muted"}`}>{work.favorite ? "♥" : "♡"}</button>
            <Stars value={work.rating} onChange={(rating) => patch({ rating })} />
          </div>
          <div className="flex gap-1.5">
            {(Object.keys(statusLabel) as Status[]).map((s) => (
              <Chip key={s} active={work.status === s} onClick={() => patch({ status: work.status === s ? "" : s })}>{statusLabel[s]}</Chip>
            ))}
          </div>
          {cols.length > 0 && (
            <div>
              <div className="mb-1 text-xs text-muted">コレクション</div>
              <div className="flex flex-wrap gap-1.5">
                {cols.map((c) => <Chip key={c.id} active={inCol(c.id)} onClick={() => toggleCol(c.id)}>{c.name}</Chip>)}
              </div>
            </div>
          )}
        </div>
      </div>
      {work.description && <p className="mt-4 whitespace-pre-line text-sm leading-relaxed text-muted">{work.description}</p>}
      <h2 className="mb-1 mt-6 text-sm text-muted">トラック ({tracks.length})</h2>
      <ul>
        {tracks.map((t) => {
          const p = prog[t.path];
          const head = t.dir !== lastDir ? (lastDir = t.dir) : null;
          const playing = player.work?.id === id && player.track?.path === t.path;
          return (
            <li key={t.path}>
              {head && <div className="mt-3 text-xs text-muted">{head}</div>}
              <button onClick={() => player.play(work, t.path)}
                className={`flex w-full items-center justify-between gap-3 border-b border-line py-2.5 text-left text-sm ${playing ? "text-accent" : ""}`}>
                <span className="min-w-0 truncate">{t.name}</span>
                {p && <span className="shrink-0 text-xs text-muted tabular-nums">{fmtTime(p.position)}{p.duration ? ` / ${fmtTime(p.duration)}` : ""}</span>}
              </button>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
