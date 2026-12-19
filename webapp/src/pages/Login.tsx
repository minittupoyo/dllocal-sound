import { useState } from "react";
import { api } from "../lib/api";

export default function Login({ onDone }: { onDone: () => void }) {
  const [pw, setPw] = useState("");
  const [err, setErr] = useState("");
  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    try { await api.login(pw); onDone(); } catch (e) { setErr((e as Error).message); }
  };
  return (
    <form onSubmit={submit} className="mx-auto mt-[20vh] flex max-w-xs flex-col gap-3 p-4">
      <h1 className="text-xl font-semibold">DLlocal Sound</h1>
      <input type="password" autoFocus value={pw} onChange={(e) => setPw(e.target.value)} placeholder="パスワード"
        className="rounded-lg border border-line bg-surface px-3 py-2 outline-none focus:border-accent" />
      {err && <p className="text-sm text-red-400">{err}</p>}
      <button className="rounded-lg bg-accent py-2 font-medium text-black">ログイン</button>
    </form>
  );
}
