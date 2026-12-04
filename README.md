# Debug Toggles

Androidアプリのデバッグ用に、**画面常時ON**・**TalkBack ON/OFF**・**ナビゲーションモード（ジェスチャー / 3ボタン）** を
クイック設定タイル・ホーム画面ウィジェットからワンタップで切り替えるツール。

## 仕組み

| 機能 | 実装 | 必要なもの |
|---|---|---|
| 画面常時ON | 1x1px の透明オーバーレイ（`FLAG_KEEP_SCREEN_ON` / タッチ・フォーカス素通し）＋ プロセス維持用FGS | 「他のアプリの上に重ねて表示」 |
| TalkBack | Shizuku の UserService（shell権限）で `settings put secure enabled_accessibility_services` を書き換え（他の有効なサービスは残す） | Shizuku、TalkBack 本体 |
| ナビゲーションモード | 同じく shell 権限で `cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural / threebutton` | Shizuku |

画面常時ONは「充電中はスリープしない」設定を使わないため、MDMでその設定がロックされていても動作する。

## セットアップ

1. Android Studio でこのフォルダを開いてビルド・インストール
   （コマンドラインなら `./gradlew installDebug`）
2. アプリを開き「セットアップ」の各項目を許可
   - 他のアプリの上に重ねて表示
   - Shizuku（未導入なら Shizuku をインストールし、ワイヤレスデバッグ or adb で起動 → 権限を許可）
   - 通知（Android 13+、常時ON中の通知表示用。なくても動作する）
3. 「クイック設定タイル」からタイルを追加（Android 13+）、またはシェードの編集から手動で追加
4. 必要ならホーム画面に「Debug Toggles」ウィジェットを配置

タイルを長押しするとこのアプリの画面が開く。

## 注意点

- 常時ON中は Android の「他のアプリの上に表示中」通知と、このアプリのFGS通知が出る（通知から OFF にできる）
- オーバーレイが対象アプリのウィンドウと重なるため、`MotionEvent` に `FLAG_WINDOW_IS_PARTIALLY_OBSCURED`
  が付くことがある。タップジャッキング対策の挙動をデバッグする際は OFF にしておく
- UI Automator の dump にオーバーレイのウィンドウ（`DebugToggles:KeepScreenOn`）が含まれることがある
- MDMで `DISALLOW_CREATE_WINDOWS` 等が入っているとオーバーレイは作れない
- MDMで開発者向けオプション / USB・ワイヤレスデバッグが無効化されていると Shizuku が起動できず、TalkBack とナビゲーションモードの切り替えは使えない
- ナビゲーションモードの切り替えは Pixel など AOSP に近い端末向け。メーカー独自のナビゲーション設定を持つ端末では効かないことがある
- ナビゲーションモードを切り替えると、表示中のアプリは再構成（Configuration 変更）される
- TalkBack が ON の間は、タイルやウィジェットの操作もダブルタップになる（OFF に戻すときも同様）
- Shizuku の状態は端末再起動でリセットされるため、再起動後は Shizuku の再起動が必要
- R8 を有効にする場合は `ShellService` を keep すること（UserService はクラス名で起動されるため）

## 拡張

`ShizukuShell.exec("...")` で任意の shell コマンドを実行できるので、同じ形でタイルを足せる。例:

- フォントスケール: `settings put system font_scale 1.3`
- アニメーションOFF: `settings put global window_animation_scale 0`（transition / animator も同様）
- 表示サイズ: `wm density 480` / `wm density reset`
- アプリ単位ロケール: `cmd locale set-app-locales <pkg> --locales ja-JP`
