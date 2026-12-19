import { useEffect, useState } from "react";
import { api, type Facets, type Progress, type Work } from "../lib/api";
import { Chip, Cover, Grid, Spinner, WorkCard } from "../components/ui";
import { usePlayer } from "../lib/player";

const sorts = [
  ["added", "追加順"], ["title", "タイトル"], ["maker", "サークル"],
  ["release", "発売日"], ["rating", "評価"], ["played", "再生順"],
] as const;
const PAGE = 60;

function Continue() {
  const [items, setItems] = useState<{ p: Progress; w: Work }[]>([]);
  const player = usePlayer();
  useEffect(() => {
    (async () => {
      const recent = await api.recent(8);
      const { works } = await api.works({ sort: "played", limit: 50 });
      const map = new Map(works.map((w) => [w.id, w]));
      setItems(recent.flatMap((p) => { const w = map.get(p.work_id!); return w ? [{ p, w }] : []; }));
    })().catch(() => {});
  }, []);
  if (!items.length) return null;
  return (
    <section className="mb-5">
      <h2 className="mb-2 text-sm text-muted">続きから</h2>
      <div className="flex gap-3 overflow-x-auto pb-1">
        {items.map(({ p, w }) => (
          <button key={w.id} onClick={() => player.play(w)} className="w-28 shrink-0 text-left">
            <Cover work={w} w={160} className="rounded-lg" />
            <div className="mt-1 text-xs line-clamp-2">{w.title}</div>
            <div className="h-0.5 bg-line mt-1"><div className="h-full bg-accent" style={{ width: `${p.duration ? Math.min(100, (p.position / p.duration) * 100) : 0}%` }} /></div>
          </button>
        ))}
      </div>
    </section>
  );
}

export default function Library({ favoritesOnly = false }: { favoritesOnly?: boolean }) {
  const [q, setQ] = useState("");
  const [sort, setSort] = useState("added");
  const [f, setF] = useState<Record<string, string>>({});
  const [showFilter, setShowFilter] = useState(false);
  const [facets, setFacets] = useState<Facets | null>(null);
  const [works, setWorks] = useState<Work[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => { api.facets().then(setFacets).catch(() => {}); }, []);

  const query = { q, sort, ...f, ...(favoritesOnly ? { favorite: "1" } : {}) };
  const key = JSON.stringify(query);

  useEffect(() => {
    setLoading(true);
    const t = setTimeout(() => {
      api.works({ ...query, limit: PAGE }).then((r) => { setWorks(r.works); setTotal(r.total); }).finally(() => setLoading(false));
    }, 250);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key]);

  const more = async () => {
    const r = await api.works({ ...query, limit: PAGE, offset: works.length });
    setWorks((w) => [...w, ...r.works]);
  };
  const toggle = (k: string, v: string) => setF((p) => { const n = { ...p }; if (n[k] === v) delete n[k]; else n[k] = v; return n; });
  const active = Object.entries(f);

  return (
    <div className="p-3">
      <h1 className="sr-only">{favoritesOnly ? "お気に入り" : "ライブラリ"}</h1>
      {!favoritesOnly && !q && !active.length && <Continue />}
      <div className="sticky top-0 z-30 -mx-3 mb-3 bg-bg/95 px-3 py-2 backdrop-blur">
        <div className="flex gap-2">
          <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="タイトル・サークル・声優・ジャンル"
            className="min-w-0 flex-1 rounded-lg border border-line bg-surface px-3 py-2 text-sm outline-none focus:border-accent" />
          <select value={sort} onChange={(e) => setSort(e.target.value)}
            className="rounded-lg border border-line bg-surface px-2 text-sm">
            {sorts.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </select>
          <button onClick={() => setShowFilter((s) => !s)}
            className={`rounded-lg border px-3 text-sm ${active.length ? "border-accent text-accent" : "border-line"}`}>
            絞込{active.length ? ` ${active.length}` : ""}
          </button>
        </div>
        {showFilter && facets && (
          <div className="mt-2 max-h-[45vh] space-y-3 overflow-y-auto rounded-lg border border-line bg-surface p-3">
            {([
              ["status", "状態", [["listening", "聴取中"], ["finished", "聴了"], ["on_hold", "保留"]]],
              ["age", "年齢区分", facets.ages.map((a) => [a.name, `${a.name} (${a.count})`])],
              ["work_type", "形式", facets.work_types.map((a) => [a.name, `${a.name} (${a.count})`])],
              ["creator", "声優", (facets.creators.voice_by ?? []).slice(0, 60).map((a) => [a.name, `${a.name} (${a.count})`])],
              ["maker", "サークル", facets.makers.slice(0, 60).map((a) => [a.name, `${a.name} (${a.count})`])],
              ["genre", "ジャンル", facets.genres.slice(0, 80).map((a) => [a.name, `${a.name} (${a.count})`])],
            ] as [string, string, string[][]][]).map(([k, label, opts]) => opts.length > 0 && (
              <div key={k}>
                <div className="mb-1 text-xs text-muted">{label}</div>
                <div className="flex flex-wrap gap-1.5">
                  {opts.map(([v, l]) => <Chip key={v} active={f[k] === v} onClick={() => toggle(k, v)}>{l}</Chip>)}
                </div>
              </div>
            ))}
            {active.length > 0 && <button onClick={() => setF({})} className="text-xs text-accent">絞り込みを解除</button>}
          </div>
        )}
      </div>
      {loading && !works.length ? <Spinner /> : (
        <>
          <div className="mb-2 text-xs text-muted">{total}件</div>
          <Grid>{works.map((w) => <WorkCard key={w.id} work={w} />)}</Grid>
          {works.length < total && (
            <button onClick={more} className="mx-auto mt-6 block rounded-lg border border-line px-6 py-2 text-sm">もっと見る</button>
          )}
        </>
      )}
    </div>
  );
}
