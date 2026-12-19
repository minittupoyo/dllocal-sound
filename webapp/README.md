# DLlocal Sound

[DLlocal](https://github.com/minittupoyo/dllocal)サーバーに接続する、DLsite Sound風の音声プレイヤー(Vite + React + TypeScript + Tailwind CSS v4)。

```
npm install
npm run dev      # http://localhost:5173
npm run build && npm run preview
```

`/api` と `/library` はVite経由でサーバーへプロキシします(CORS回避とCookie認証のため)。接続先は既定で `https://example.com` で、`.env` の `DLLOCAL_SERVER` で変更できます。

機能: 検索・絞り込み・並び替え、続きから再生、再生位置の保存と再開、倍速、字幕(lrc/vtt/srt)、お気に入り・評価・聴取状態、コレクション、Media Session対応。
