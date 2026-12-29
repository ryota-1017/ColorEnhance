# Color Enhance

**中国版 OnePlus 13T (`PKX110` / ColorOS 17) を root なし・Shizuku なしの「アプリ1個だけ」で便利にする非公式ユーティリティアプリ**です。  
[Obtainium](https://github.com/ImranR98/Obtainium) からの自動更新に対応しています。

[![Download Latest APK](https://img.shields.io/github/v/release/ryota-1017/ColorEnhance?label=Download%20APK&style=for-the-badge)](https://github.com/ryota-1017/ColorEnhance/releases/latest)

---

## 主な機能（すべてアプリ単体で完結）

| 機能 | 内容 |
| :--- | :--- |
| **① ライブ通知（流体雲）＆ 確認コードコピー** | 届いた確認コード（OTP）を大きく表示し、ワンタップでコピー（SMSの機密通知伏せ字制限も直接読み取りで回避）。通話・ナビ・選択したアプリの通知も ColorOS 17 の流体雲（Live Updates）およびインカメラ周辺カプセルに表示します。 |
| **② かこって検索（Circle to Search）** | 縦画面でホームバーを長押しするだけで Google の「かこって検索」を起動（素早い上スワイプのホーム/履歴操作はそのまま通ります）。クイック設定タイルやショートカットキー割り当てにも対応。 |
| **③ 電源ボタン長押しで Gemini** | 電源長押しで小布助手（Breeno）が開いた瞬間に自動で閉じて Gemini へ切り替え。さらにチラつきゼロの「音量上ボタン2回押しで Gemini 即起動（音量自動復元）」も選択可能。 |
| **＋ Google Discover 右スワイプ表示** | 純正ホーム画面を表示中のみ、画面左端から右へスワイプすると Google アプリ（Discoverフィード）が左からスライドインします（他アプリ内の戻るジェスチャーには干渉しません）。 |
| **⑥ 通知・電力の連続設定アシスタント** | LINE や Gmail など通知が遅れやすいアプリを選び、ColorOS の「自動起動（自启动）」一覧と各アプリの「バックグラウンド動作許可」画面を連続で開いて素早く設定できます。 |

---

## プライバシー

- **インターネット権限（`INTERNET`）を一切持ちません。**
- 通知本文や確認コード（OTP）、タッチ操作の判定は 100% 端末内だけで処理され、保存や外部送信は一切行われません。

---

## Obtainium での導入方法（おすすめ）

1. スマホの **Obtainium** を開き、「アプリを追加（Add App）」をタップします。
2. **アプリのソース URL** に以下を入力して追加します：
   ```text
   https://github.com/ryota-1017/ColorEnhance
   ```
3. インストール後、アプリを開いて以下の初期設定（最初だけ1回）を行います。

---

## 初期設定手順（OnePlus 13T / ColorOS 17）

1. **制限付き設定を許可（最初だけ）**
   - Color Enhance アプリ内の **「手順0：制限付き設定を許可」** の「開く」をタップ（または `設定 ＞ アプリ ＞ アプリ管理 ＞ Color Enhance`）。
   - 画面右上の **「︙」＞「制限付き設定を許可」** をタップします（※野良APKで通知アクセスやユーザー補助をオンにするための Android 標準手順です）。
2. **権限をオンにする**
   - アプリ内の案内ボタンから **「1. 通知へのアクセス」**、**「2. ユーザー補助」**、**「3. 通知送信＆SMS読み取り権限」**、**「4. バッテリー制限解除」** をオンにします。
3. **Google アシスタント / Gemini の確認**
   - 「デフォルトのデジタルアシスタント設定を開く」から標準アシスタントに **Google** を選びます。
   - ColorOS の `設定 ＞ ホーム画面とロック画面` から中国版の「速覧（Breeno負一屏）」をオフにしておくと、右スワイプでの Google Discover 表示がより快適になります。

---

## クレジット・ライセンス

- ライセンス：[GPL-3.0](LICENSE)
- 着想・参考：[Origin Enhance](https://github.com/niyabebebe/OriginEnhance)（GPL-3.0）および [MiCTS](https://github.com/parallelcc/MiCTS)（GPL-3.0）
- OnePlus / OPPO / Google とは無関係の個人開発プロジェクトです。
