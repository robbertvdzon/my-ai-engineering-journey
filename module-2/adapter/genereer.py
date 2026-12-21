"""Draait de 20 einddossiers door het basismodel, zonder en met adapter, en bewaart de ruwe uitvoer.

Gebruik (in module-2/adapter, met .venv actief):  python genereer.py adapters/gekozen
"""
import json
import sys
import time
from pathlib import Path

from huggingface_hub.constants import HF_HUB_CACHE
from mlx_lm import load, stream_generate

MODEL = "Qwen/Qwen2.5-1.5B-Instruct"
hier = Path(__file__).parent
adapter = sys.argv[1]

# Dezelfde instructie als in de training, en de eindset in hetzelfde formaat als de Kotlin-code leest.
systeem = json.loads((hier / "data/train.jsonl").read_text().splitlines()[0])["messages"][0]["content"]
dossiers = []
for regel in (hier / "../proeftuin/testsets/b6-eind.txt").read_text().splitlines():
    if regel.strip():
        delen = regel.split("|", 5)
        dossiers.append((delen[0], delen[5].replace(" || ", "\n\n")))

revisie = (Path(HF_HUB_CACHE) / f"models--{MODEL.replace('/', '--')}" / "refs/main").read_text().strip()
print("modelrevisie", revisie)
(hier / "resultaten").mkdir(exist_ok=True)

for naam, pad in (("zonder-adapter", None), ("met-adapter", adapter)):
    model, tokenizer = load(MODEL, adapter_path=pad)
    regels = []
    for dossier_id, tekst in dossiers:
        berichten = [{"role": "system", "content": systeem}, {"role": "user", "content": tekst}]
        prompt = tokenizer.apply_chat_template(berichten, add_generation_prompt=True)
        start = time.perf_counter()
        uitvoer, stop = "", None
        # Zonder sampler kiest stream_generate steeds het waarschijnlijkste token (temperatuur 0).
        for stuk in stream_generate(model, tokenizer, prompt, max_tokens=128):
            uitvoer += stuk.text
            stop = stuk.finish_reason or stop
        ms = (time.perf_counter() - start) * 1000
        regels.append(json.dumps({"id": dossier_id, "uitvoer": uitvoer, "stop": stop, "ms": round(ms)}, ensure_ascii=False))
    (hier / f"resultaten/{naam}.jsonl").write_text("\n".join(regels) + "\n")
    print(naam, len(regels), "dossiers klaar")
