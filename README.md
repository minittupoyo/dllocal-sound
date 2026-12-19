# DLlocal Sound

[DLlocal](https://github.com/minittupoyo/dllocal)サーバーに接続するDLsite Sound風の音声プレイヤー(Android、Kotlin + Jetpack Compose)。

```
./gradlew :app:assembleDebug
android run app/build/outputs/apk/debug/app-debug.apk   # または adb install -r
```

初回起動でサーバーURLとパスワードを入力します。認証はBearerトークン(30日、起動時に更新)です。

- `data/`: APIクライアント(OkHttp + kotlinx.serialization)、モデル、字幕パーサー
- `playback/`: Media3のMediaSessionService(バックグラウンド再生、再生位置の保存)とUI側のコントローラー
- `ui/`: ライブラリ、作品、コレクション、再生画面
- `webapp/`: 先に作ったWeb版(Vite + React)。不要なら削除してください
