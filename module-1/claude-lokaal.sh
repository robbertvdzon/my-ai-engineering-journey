#!/bin/sh
# Claude Code tegen de eigen Kotlin-API (start eerst ApiMain). Geldt alleen voor deze ene sessie.
# Gebruik:  sh module-1/claude-lokaal.sh tiktak
#           sh module-1/claude-lokaal.sh digit-recognizer
# Extra argumenten gaan naar claude, bijvoorbeeld:  ... tiktak -p "tik tak tik"
model="${1:?gebruik: claude-lokaal.sh tiktak|digit-recognizer}"
shift
# Een eigen configuratiemap en een verzonnen token: je echte login gaat niet naar de testserver.
unset ANTHROPIC_API_KEY
export CLAUDE_CONFIG_DIR="$HOME/.claude-lokaal-test"
export ANTHROPIC_BASE_URL="http://127.0.0.1:${PORT:-8766}"
export ANTHROPIC_AUTH_TOKEN="lokaal-test"
export CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1
export CLAUDE_CODE_MAX_RETRIES=1
# Claude Code kent onze modelnamen niet en waarschuwt dan. Dit is alleen voor Claude Code zelf:
# het model leest nog steeds maar 8 tokens. Niet zo klein zetten, anders gaat Claude Code steeds samenvatten.
export CLAUDE_CODE_MAX_CONTEXT_TOKENS=200000
exec claude --model "$model" "$@"
