import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api, type Collection } from "../lib/api";
import { Grid, Spinner, WorkCard } from "../components/ui";

export function Collections() {
  const [list, setList] = useState<Collection[] | null>(null);
  const [name, setName] = useState("");
  const load = () => api.collections().then(setList);
  useEffect(() => { load(); }, []);
  const create = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    await api.createCollection(name.trim());
    setName(""); load();
  };
  return (
    <div className="p-3">
      <form onSubmit={create} className="mb-4 flex gap-2">
        <input value={name} onChange={(e) => setName(e.target.value)} placeholder="新しいコレクション名"
          className="min-w-0 flex-1 rounded-lg border border-line bg-surface px-3 py-2 text-sm outline-none focus:border-accent" />
        <button className="rounded-lg bg-accent px-4 text-sm text-black">作成</button>
      </form>
      {!list ? <Spinner /> : list.length === 0 ? <p className="text-sm text-muted">コレクションはまだありません</p> : (
        <ul className="divide-y divide-line">
          {list.map((c) => (
            <li key={c.id}>
              <Link to={`/collections/${c.id}`} className="flex items-center justify-between py-3">
                <span>{c.name}</span><span className="text-xs text-muted">{c.count}作品</span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function CollectionPage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const [c, setC] = useState<Collection | null>(null);
  useEffect(() => { api.collection(id).then(setC); }, [id]);
  if (!c) return <Spinner />;
  const rename = async () => {
    const n = prompt("コレクション名", c.name)?.trim();
    if (n) setC({ ...c, ...(await api.renameCollection(id, n)) });
  };
  const del = async () => {
    if (confirm(`「${c.name}」を削除しますか? (作品は削除されません)`)) { await api.deleteCollection(id); nav("/collections"); }
  };
  return (
    <div className="p-3">
      <button onClick={() => nav("/collections")} className="mb-3 text-sm text-muted">← コレクション</button>
      <div className="mb-4 flex items-center justify-between gap-3">
        <h1 className="text-lg font-semibold">{c.name}</h1>
        <div className="flex gap-3 text-sm">
          <button onClick={rename} className="text-accent">名前変更</button>
          <button onClick={del} className="text-red-400">削除</button>
        </div>
      </div>
      <Grid>{c.works?.map((w) => <WorkCard key={w.id} work={w} />)}</Grid>
    </div>
  );
}
