import { useEffect, useState } from "react";
import { NavLink, Navigate, Route, Routes } from "react-router-dom";
import { api, setUnauthorizedHandler } from "./lib/api";
import { MiniPlayer } from "./components/Player";
import { Spinner } from "./components/ui";
import Login from "./pages/Login";
import Library from "./pages/Library";
import WorkPage from "./pages/WorkPage";
import { CollectionPage, Collections } from "./pages/Collections";

const nav = [
  { to: "/", label: "ライブラリ" },
  { to: "/collections", label: "コレクション" },
  { to: "/favorites", label: "お気に入り" },
];

export default function App() {
  const [authed, setAuthed] = useState<boolean | null>(null);

  useEffect(() => {
    setUnauthorizedHandler(() => setAuthed(false));
    api.session().then((s) => setAuthed(!s.auth_required || s.authenticated)).catch(() => setAuthed(false));
  }, []);

  if (authed === null) return <Spinner />;
  if (!authed) return <Login onDone={() => setAuthed(true)} />;

  return (
    <div className="mx-auto max-w-5xl pb-[calc(8.5rem+env(safe-area-inset-bottom))]">
      <Routes>
        <Route path="/" element={<Library />} />
        <Route path="/favorites" element={<Library favoritesOnly />} />
        <Route path="/works/:id" element={<WorkPage />} />
        <Route path="/collections" element={<Collections />} />
        <Route path="/collections/:id" element={<CollectionPage />} />
        <Route path="*" element={<Navigate to="/" />} />
      </Routes>
      <MiniPlayer />
      <nav className="fixed inset-x-0 bottom-0 z-40 flex border-t border-line bg-bg pb-[env(safe-area-inset-bottom)]">
        {nav.map((n) => (
          <NavLink key={n.to} to={n.to} end
            className={({ isActive }) => `flex-1 py-3.5 text-center text-xs ${isActive ? "text-accent" : "text-muted"}`}>
            {n.label}
          </NavLink>
        ))}
        <button onClick={() => api.logout().then(() => setAuthed(false))} className="flex-1 text-center text-xs text-muted">ログアウト</button>
      </nav>
    </div>
  );
}
