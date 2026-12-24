#!/bin/sh
# Start de lokale reranker (bge-reranker-v2-m3, cross-encoder) via llama-server. Alleen bereikbaar vanaf deze computer.
# Het model (GGUF, ca. 0,6 GB) staat buiten de repository: ~/.cache/hkh-zoekproeftuin/. Eenmalig ophalen:
#   curl -L -o ~/.cache/hkh-zoekproeftuin/bge-reranker-v2-m3-Q8_0.gguf \
#     https://huggingface.co/gpustack/bge-reranker-v2-m3-GGUF/resolve/main/bge-reranker-v2-m3-Q8_0.gguf
# Poort en model zijn te wisselen met RERANK_POORT en RERANK_MODEL. Stoppen: Ctrl-C.
model="${RERANK_MODEL:-$HOME/.cache/hkh-zoekproeftuin/bge-reranker-v2-m3-Q8_0.gguf}"
exec llama-server -m "$model" --reranking --host 127.0.0.1 --port "${RERANK_POORT:-8087}" -c 8192 -b 2048 -ub 2048
