# 0004 アノテーションプロセッサ非依存の軽量DI設計

## Context
Android公式ではHilt (Dagger) が推奨されていますが、HiltはKSPまたはkaptによるコード生成を必要とし、LinuxコンテナやCodespaces環境でのGradleビルド時間およびIDEインデックス処理に大きなオーバーヘッドを与えます。また、純粋Kotlinモジュール（`:core:domain`）との統合においても余分な依存関係が生じます。

## Decision
アノテーションプロセッサに依存しない手動依存性注入（Pure Constructor Injection）またはKoinを採用します。オブジェクトの生成・提供はプレーンなKotlinコードで管理します。

## Consequences
- ビルド時のコード生成ステップが不要となり、Linux環境やCIでのビルドおよび差分コンパイル速度が大幅に向上します。
- コンパイル時の依存関係グラフ検証（Daggerが提供する安全性）は失われるため、DI設定の検証は単体テスト・起動時テストによって担保する必要があります。
