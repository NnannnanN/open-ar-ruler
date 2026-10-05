# 0002 純粋Kotlinによるコア・ドメインモジュールの分離

## Context
ARCoreやSceneviewなどのライブラリ型（`Pose`, `Vector3`, `Node`等）やAndroidフレームワーク型（`Context`, `Parcelable`等）がドメインロジック（3D幾何計算、計測状態マシン、単位変換など）に混入すると、Linux環境でのテスト実行にAndroid SDKやRobolectricが必要になり、ビルドとテストのフィードバックループが遅くなります。

## Decision
`:core:domain` を純粋なKotlin JVMライブラリ（`kotlin("jvm")` プラグイン）として作成し、Android frameworkやARCoreへの依存を0にします。3D座標やクォータニオンなどの幾何プリミティブは独自の値オブジェクト（`Vector3D`など）として定義し、ARCoreやUI層との境界でマッピングを行います。

## Consequences
- Linux環境において、Android SDK環境のセットアップやエミュレータ/Robolectricの初期化なしで、`./gradlew :core:domain:test` を数秒以内で高速実行できます。
- ARCoreの`Pose`やSceneviewの型との相互変換コード（マッパー）が境界レイヤで必要になります。
