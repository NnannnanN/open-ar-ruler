# open-ar-ruler

Kotlin、Jetpack Compose、Google ARCoreで構築された、プライバシー重視のオープンソースAndroid用AR定規アプリケーション。

[![CI](https://github.com/NnannnanN/open-ar-ruler/actions/workflows/ci.yml/badge.svg)](https://github.com/NnannnanN/open-ar-ruler/actions)
[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

> [English documentation is available here (README.md)](README.md)

---

## 主な特徴

- **手振れ知らずの高精度打点**: 画面中央固定のレティクル（照準）と配置ボタンにより、画面タップ時の手振れによる位置ずれを防止。
- **厳格な平面スナップ**: 検出された水平面および垂直面にのみ打点を制限し、高い計測信頼性と再現性を確保（[ADR-0003](docs/adr/0003-plane-restricted-raycasting-for-accuracy.md)）。
- **リアルタイムなプレビューセグメント**: 打点前の移動中も最新アンカーから照準へのラバーバンド線と動的距離をライブ表示。
- **折れ線・累積距離計測**: 2点間の直線距離だけでなく、連続打点による周囲長や複数区間の合計累積距離を計測可能。
- **言語と単位の完全分離 & i18n**: 日本語および英語の完全対応。表示言語に依存せず、メートル法（cm/m）とヤード・ポンド法（in/ft）を自由に切り替え可能（[ADR-0005](docs/adr/0005-independent-measurement-unit-and-per-app-language-preferences.md)）。
- **1手取り消し (Undo) と全リセット**: 打ち間違えた直近のアンカーを1手戻すUndoおよびワンタップ全消去。
- **Linux環境・ヘッドレスCIでの完結**: ARCoreインフラをポート（`ArSessionPort`）で抽象化（[ADR-0001](docs/adr/0001-ports-and-adapters-for-ar-session.md)）し、実機やKVMエミュレータなしで3D計算やUIフローをLinux上で高速にテスト可能。

---

## アーキテクチャ & ドメインモデル

- **ドメイン用語集**: [GLOSSARY.md](GLOSSARY.md)（正統ドメイン語彙の定義）
- **アーキテクチャ決定記録 (ADRs)**:
  - [ADR-0001: ARセッションのポート＆アダプター化によるLinux環境テスト完結](docs/adr/0001-ports-and-adapters-for-ar-session.md)
  - [ADR-0002: 純粋Kotlinによるコア・ドメインモジュールの分離](docs/adr/0002-pure-kotlin-domain-module.md)
  - [ADR-0003: 計測精度担保のための検出平面への打点制限](docs/adr/0003-plane-restricted-raycasting-for-accuracy.md)
  - [ADR-0004: アノテーションプロセッサ非依存の軽量DI設計](docs/adr/0004-lightweight-di-without-annotation-processing.md)
  - [ADR-0005: 計測単位の言語非依存性とOS標準アプリ別言語設定の採用](docs/adr/0005-independent-measurement-unit-and-per-app-language-preferences.md)

---

## Linux環境での開発とテスト

### 前提環境
- JDK 17 または 21
- Android SDK (API 35) または同梱の [DevContainer](.devcontainer/) を使用

### テストの実行
純粋Kotlinドメインテストの実行（Android依存なしで1秒未満で完結）:
```bash
./gradlew :core:domain:test
```

全検証チェック（単体テスト、Robolectric、Linter）の実行:
```bash
./gradlew check
```

---

## リリースと Android へのインストール

インストール可能な署名済み Release APK（`open-ar-ruler-vX.Y.Z.apk`）は [GitHub Releases](https://github.com/NnannnanN/open-ar-ruler/releases) に公開されます。

### 新しいリリースの作成

1. **Actions → Release → Run workflow** を開きます。
2. バージョン更新種別（`patch` / `minor` / `major`）だけを選択して実行します。
3. 最新の `vX.Y.Z` タグから次の SemVer タグと Android `versionCode` を自動算出し、`./gradlew check`・署名済み Release APK のビルドと署名検証・タグ作成・GitHub Releases 公開まで自動で行います。

### リリース用キーストア署名（任意）

以下の 4 つの GitHub Actions Secrets がすべて設定されている場合は本番キーストアで署名され、未設定の場合はすぐインストール確認できるようデバッグ鍵で仮署名されます。

- `RELEASE_KEYSTORE_BASE64`: Base64 エンコードした `.jks` / `.keystore` ファイル（`base64 -w0 release.jks`）
- `RELEASE_KEYSTORE_PASSWORD`: キーストアパスワード
- `RELEASE_KEY_ALIAS`: キーエイリアス
- `RELEASE_KEY_PASSWORD`: キーパスワード

---

## ライセンス

[Apache License, Version 2.0](LICENSE) のもとで公開されています。
