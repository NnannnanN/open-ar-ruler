# Agents

## Agent skills

### Issue tracker

GitHub Issues via `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

Canonical triage roles (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context repository layout. See `docs/agents/domain.md`.

## Rules

### Language

セッション内のユーザーへの質問・回答は全て日本語で行う。

### 質問方法

セッション内でユーザーに質問がある場合は `ask_questions` ツールを用いて質問する。