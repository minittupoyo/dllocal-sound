import { Link } from "react-router-dom";
import { coverUrl, type Work } from "../lib/api";

export function Cover({ work, w = 320, className = "" }: { work: Pick<Work, "id" | "cover_url">; w?: number; className?: string }) {
  return (
    <div className={`aspect-square bg-surface overflow-hidden ${className}`}>
      {work.cover_url && <img src={coverUrl(work.id, w)} alt="" loading="lazy" className="size-full object-cover" />}
    </div>
  );
}

export function WorkCard({ work }: { work: Work }) {
  return (
    <Link to={`/works/${work.id}`} className="block group min-w-0">
      <div className="relative">
        <Cover work={work} className="rounded-lg" />
        {work.favorite && <span className="absolute top-1.5 right-1.5 text-red-400 text-lg drop-shadow">♥</span>}
        {work.age && work.age !== "全年齢" && (
          <span className="absolute bottom-1.5 left-1.5 rounded bg-black/70 px-1.5 text-[10px]">{work.age}</span>
        )}
      </div>
      <div className="mt-1.5 text-sm leading-snug line-clamp-2 group-hover:text-accent">{work.title}</div>
      <div className="text-xs text-muted truncate">{work.maker}</div>
    </Link>
  );
}

export const Grid = ({ children }: { children: React.ReactNode }) => (
  <div className="grid grid-cols-[repeat(auto-fill,minmax(140px,1fr))] gap-x-3 gap-y-5">{children}</div>
);

export function Stars({ value, onChange }: { value: number; onChange?: (v: number) => void }) {
  return (
    <span className="inline-flex">
      {[1, 2, 3, 4, 5].map((n) => (
        <button key={n} type="button" disabled={!onChange}
          onClick={() => onChange?.(n === value ? 0 : n)}
          className={`px-0.5 text-xl ${n <= value ? "text-yellow-400" : "text-line"}`}>★</button>
      ))}
    </span>
  );
}

export const Chip = ({ children, active, onClick }: { children: React.ReactNode; active?: boolean; onClick?: () => void }) => (
  <button onClick={onClick}
    className={`rounded-full border px-3 py-1 text-xs whitespace-nowrap ${active ? "border-accent bg-accent/15 text-accent" : "border-line text-muted"}`}>
    {children}
  </button>
);

export const Spinner = () => <div className="p-8 text-center text-muted text-sm">読み込み中…</div>;
