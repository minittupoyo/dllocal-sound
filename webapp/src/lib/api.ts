export interface Work {
  id: number;
  product_id: string | null;
  title: string;
  maker: string | null;
  work_type: string | null;
  age: string | null;
  genres: string[];
  creators: Record<string, string[]>;
  release_date: string | null;
  description: string | null;
  cover_url: string | null;
  size: number;
  favorite: boolean;
  rating: number;
  status: Status | null;
}
export type Status = "listening" | "finished" | "on_hold";
export interface WorkDetail extends Work {
  files: { path: string; size: number }[];
  collection_ids: number[];
}
export interface Track {
  path: string;
  dir: string;
  name: string;
  size: number;
  mime: string;
  url: string;
  subtitle: { path: string; url: string } | null;
}
export interface Progress {
  work_id?: number;
  path: string;
  position: number;
  duration: number | null;
  updated_at: string;
}
export interface Collection {
  id: number;
  name: string;
  count: number;
  cover_url: string | null;
  works?: Work[];
}
export interface Facet { name: string; count: number }
export interface Facets {
  total: number;
  makers: Facet[];
  genres: Facet[];
  work_types: Facet[];
  ages: Facet[];
  creators: Record<string, Facet[]>;
}

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

let onUnauthorized: () => void = () => {};
export const setUnauthorizedHandler = (fn: () => void) => { onUnauthorized = fn; };

async function request<T>(path: string, init?: RequestInit): Promise<{ data: T; res: Response }> {
  const res = await fetch(path, {
    ...init,
    credentials: "same-origin",
    headers: init?.body ? { "Content-Type": "application/json", ...init.headers } : init?.headers,
  });
  if (!res.ok) {
    let detail = res.statusText;
    try { detail = (await res.json()).detail ?? detail; } catch { /* noop */ }
    if (res.status === 401 && !path.startsWith("/api/login")) onUnauthorized();
    throw new ApiError(res.status, detail);
  }
  return { data: (await res.json()) as T, res };
}

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) });
const get = async <T,>(p: string) => (await request<T>(p)).data;

export interface WorkQuery {
  q?: string; sort?: string; maker?: string; genre?: string; creator?: string;
  work_type?: string; age?: string; status?: string; favorite?: string;
  collection?: number; limit?: number; offset?: number;
}
const qs = (o: Record<string, unknown>) => {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(o)) if (v !== undefined && v !== "" && v !== null) p.set(k, String(v));
  const s = p.toString();
  return s ? `?${s}` : "";
};

export const api = {
  version: () => get<{ version: string; api_version: number; auth_required: boolean }>("/api/version"),
  session: () => get<{ auth_required: boolean; authenticated: boolean }>("/api/session"),
  login: (password: string) => request<{ ok: boolean }>("/api/login", json("POST", { password })),
  logout: () => request("/api/logout", { method: "POST" }),
  works: async (q: WorkQuery) => {
    const { data, res } = await request<Work[]>(`/api/works${qs({ ...q, brief: "1" })}`);
    return { works: data, total: Number(res.headers.get("X-Total-Count") ?? data.length) };
  },
  work: (id: number) => get<WorkDetail>(`/api/works/${id}`),
  setState: (id: number, s: { favorite?: boolean; rating?: number; status?: Status | "" }) =>
    request<Work>(`/api/works/${id}/state`, json("PUT", s)).then((r) => r.data),
  facets: () => get<Facets>("/api/facets"),
  tracks: (id: number) => get<Track[]>(`/api/works/${id}/tracks`),
  workProgress: (id: number) => get<{ last: Progress | null; tracks: Progress[] }>(`/api/works/${id}/progress`),
  saveProgress: (id: number, p: { path: string; position: number; duration?: number; updated_at?: string }) =>
    request<Progress>(`/api/works/${id}/progress`, json("PUT", p)).then((r) => r.data),
  recent: (limit = 20) => get<Progress[]>(`/api/progress${qs({ limit })}`),
  collections: () => get<Collection[]>("/api/collections"),
  collection: (id: number) => get<Collection>(`/api/collections/${id}`),
  createCollection: (name: string) => request<Collection>("/api/collections", json("POST", { name })).then((r) => r.data),
  renameCollection: (id: number, name: string) => request<Collection>(`/api/collections/${id}`, json("PATCH", { name })).then((r) => r.data),
  deleteCollection: (id: number) => request(`/api/collections/${id}`, { method: "DELETE" }),
  addToCollection: (id: number, work_id: number) => request<Collection>(`/api/collections/${id}/works`, json("POST", { work_id })),
  removeFromCollection: (id: number, work_id: number) => request<Collection>(`/api/collections/${id}/works/${work_id}`, { method: "DELETE" }),
};

export const coverUrl = (id: number, w = 320) => `/api/works/${id}/cover?w=${w}`;
export const roleLabel: Record<string, string> = {
  voice_by: "声優", scenario_by: "シナリオ", illust_by: "イラスト", music_by: "音楽", created_by: "作者",
};
export const statusLabel: Record<Status, string> = { listening: "聴取中", finished: "聴了", on_hold: "保留" };
