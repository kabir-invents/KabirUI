#!/usr/bin/env python3
"""
Offline bulk translation via NLLB-200 (CTranslate2). No Google.
Fills active non-Romansh locale caches supported by the checked-in NLLB map.
"""
from __future__ import annotations

import json
import re
import sys
import time
from pathlib import Path

import ctranslate2
from huggingface_hub import snapshot_download

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
CACHE = ROOT / "work/i18n_resource_cache"
MODEL_DIR = ROOT / "work/nllb-200-distilled-600M-ct2-int8"
# Prefer a known CT2 int8 conversion with SentencePiece included.
MODEL_REPO = "mijuanlo/nllb-200-distilled-600M-ct2-int8"

sys.path.insert(0, str(Path(__file__).resolve().parent))
from flush_i18n_caches import escape_android, parse_file, unescape  # noqa: E402
from major_languages import translate_folders  # noqa: E402
from nllb_lang_map import FOLDER_TO_NLLB  # noqa: E402

PH_RE = re.compile(r"(\$[A-Za-z_][A-Za-z0-9_]*)")
SKIP = re.compile(r"^[\W\d_$%]+$", re.UNICODE)


def protect(text: str) -> tuple[str, list[str]]:
    found: list[str] = []

    def repl(m: re.Match[str]) -> str:
        found.append(m.group(1))
        return f"⟦{len(found) - 1}⟧"

    return PH_RE.sub(repl, text), found


def restore(text: str, found: list[str]) -> str:
    out = text
    for i, ph in enumerate(found):
        out = out.replace(f"⟦{i}⟧", ph).replace(f"[[{i}]]", ph)
    return out


def ensure_model() -> Path:
    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    marker = MODEL_DIR / "model.bin"
    if marker.exists() or (MODEL_DIR / "shared_vocabulary.json").exists() or list(MODEL_DIR.glob("*.bin")):
        print(f"Model ready: {MODEL_DIR}", flush=True)
        return MODEL_DIR
    print(f"Downloading {MODEL_REPO} …", flush=True)
    snapshot_download(MODEL_REPO, local_dir=str(MODEL_DIR), local_dir_use_symlinks=False)
    print("Download complete", flush=True)
    return MODEL_DIR


def load_engine(model_dir: Path):
    import os
    import sentencepiece as spm

    sp_path = model_dir / "sentencepiece.bpe.model"
    if not sp_path.exists():
        # some repos nest it
        hits = list(model_dir.rglob("sentencepiece.bpe.model"))
        if not hits:
            raise SystemExit(f"No sentencepiece model under {model_dir}")
        sp_path = hits[0]
    sp = spm.SentencePieceProcessor()
    sp.load(str(sp_path))
    logical = os.cpu_count() or 8
    workers = max(1, int(os.environ.get("NLLB_WORKERS", "1")))
    # Split CPU across locale workers; keep intra small for batch parallelism.
    inter = max(2, logical // workers)
    intra = 1
    # Prefer CUDA if present
    try:
        translator = ctranslate2.Translator(
            str(model_dir),
            device="cuda",
            compute_type="int8_float16",
            inter_threads=inter,
            intra_threads=intra,
        )
        print(f"Using CUDA inter={inter} intra={intra}", flush=True)
    except Exception:
        translator = ctranslate2.Translator(
            str(model_dir),
            device="cpu",
            compute_type="int8",
            inter_threads=inter,
            intra_threads=intra,
        )
        print(f"Using CPU int8 inter={inter} intra={intra} (logical_cpus={logical})", flush=True)
    return translator, sp


def translate_batch(translator, sp, texts: list[str], tgt: str, src: str = "eng_Latn") -> list[str]:
    if not texts:
        return []
    protected: list[str] = []
    holders: list[list[str]] = []
    for t in texts:
        p, f = protect(t)
        protected.append(p.replace("…", "..."))
        holders.append(f)
    pieces = [[src] + sp.encode_as_pieces(t) + ["</s>"] for t in protected]
    prefixes = [[tgt] for _ in texts]
    results = translator.translate_batch(
        pieces,
        target_prefix=prefixes,
        beam_size=1,
        batch_type="examples",
        max_batch_size=256,
        max_decoding_length=192,
    )
    out: list[str] = []
    for i, res in enumerate(results):
        hyp = res.hypotheses[0]
        # drop language code token if present
        if hyp and hyp[0] == tgt:
            hyp = hyp[1:]
        text = sp.decode(hyp)
        text = restore(text, holders[i]).replace("...", "…")
        out.append(text)
    return out


def write_locale(folder: str, english: dict[str, str], order: list[str], cache: dict[str, str]) -> None:
    out = RES / f"values-{folder}" / "strings_ui.xml"
    out.parent.mkdir(parents=True, exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    for name in order:
        lines.append(f'    <string name="{name}">{escape_android(cache.get(name, english[name]))}</string>')
    lines.append("</resources>")
    out.write_text("\n".join(lines) + "\n", encoding="utf-8")
    CACHE.mkdir(parents=True, exist_ok=True)
    (CACHE / f"{folder}.json").write_text(json.dumps(cache, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def should_skip(text: str) -> bool:
    t = text.strip()
    if not t:
        return True
    if SKIP.match(t):
        return True
    # Keep pure brand tokens as-is by still "translating" them into cache (copy)
    return False


def translate_locale(folder: str, english: dict[str, str], order: list[str], batch_size: int, translator, sp) -> None:
    tgt = FOLDER_TO_NLLB.get(folder)
    if not tgt:
        print(f"SKIP {folder}: no NLLB code", flush=True)
        return
    cache_path = CACHE / f"{folder}.json"
    cache: dict[str, str] = {}
    if cache_path.exists():
        cache = {
            k: unescape(v) if isinstance(v, str) else v
            for k, v in json.loads(cache_path.read_text(encoding="utf-8")).items()
        }
    pending_names = [n for n in order if n not in cache]
    print(f"{folder}/{tgt}: {len(cache)}/{len(order)} done, {len(pending_names)} pending", flush=True)
    if not pending_names:
        write_locale(folder, english, order, cache)
        return

    t_locale = time.time()
    for i in range(0, len(pending_names), batch_size):
        chunk = pending_names[i : i + batch_size]
        srcs: list[str] = []
        meta: list[str] = []
        for name in chunk:
            src = english[name]
            if should_skip(src):
                cache[name] = src
            else:
                srcs.append(src)
                meta.append(name)
        if srcs:
            try:
                outs = translate_batch(translator, sp, srcs, tgt)
            except Exception as e:
                print(f"  batch fail {folder}: {e}; copying English for chunk", flush=True)
                outs = srcs
            for name, out in zip(meta, outs):
                cache[name] = out if out and out.strip() else english[name]
        print(f"  {folder}: {len(cache)}/{len(order)}", flush=True)

    write_locale(folder, english, order, cache)
    print(f"DONE {folder}: {len(cache)}/{len(order)} in {time.time() - t_locale:.0f}s", flush=True)


def main() -> None:
    import os
    from concurrent.futures import ProcessPoolExecutor, as_completed

    batch_size = int(sys.argv[1]) if len(sys.argv) > 1 else 256
    only = sys.argv[2:] if len(sys.argv) > 2 else []
    # Parallel locale workers (each loads its own model). Cap by RAM/CPU.
    workers = int(os.environ.get("NLLB_WORKERS", "3"))

    english = parse_file(RES / "values/strings.xml")
    order = list(english.keys())
    folders = list(translate_folders().keys())
    if only:
        folders = [f for f in folders if f in only]
    # Popular first
    priority = [
        "es", "pt-rBR", "pt", "fr", "de", "hi", "in", "ja", "ko", "zh-rCN", "zh-rTW", "zh-rHK",
        "ar", "ru", "tr", "vi", "th", "ms", "b+fil", "bn", "ur", "fa", "it", "pl", "nl", "uk",
        "af", "am", "az",
    ]
    seen = set()
    ordered: list[str] = []
    for f in priority + sorted(folders):
        if f in folders and f not in seen:
            seen.add(f)
            ordered.append(f)

    # Skip already-full caches
    todo: list[str] = []
    for folder in ordered:
        cache_path = CACHE / f"{folder}.json"
        if cache_path.exists():
            cache = json.loads(cache_path.read_text(encoding="utf-8"))
            if all(n in cache for n in order):
                print(f"FULL skip {folder}", flush=True)
                continue
        todo.append(folder)

    missing_map = [f for f in todo if f not in FOLDER_TO_NLLB]
    if missing_map:
        print("WARN no NLLB map for:", missing_map, flush=True)

    print(f"TODO {len(todo)} locales, workers={workers}, batch={batch_size}", flush=True)
    t0 = time.time()

    if workers <= 1:
        model_dir = ensure_model()
        translator, sp = load_engine(model_dir)
        for folder in todo:
            translate_locale(folder, english, order, batch_size, translator, sp)
    else:
        # Multiprocess: each worker translates a slice of locales.
        ensure_model()
        with ProcessPoolExecutor(max_workers=workers) as ex:
            futs = {
                ex.submit(_worker_locale, folder, batch_size): folder
                for folder in todo
            }
            for fut in as_completed(futs):
                folder = futs[fut]
                try:
                    fut.result()
                except Exception as e:
                    print(f"FAIL {folder}: {e}", flush=True)

    # Refresh Full badges
    from sync_languages import main as sync_main  # noqa: E402

    sync_main()
    print(f"ALL OFFLINE TRANSLATION COMPLETE in {time.time() - t0:.0f}s", flush=True)


def _worker_locale(folder: str, batch_size: int) -> None:
    """Process entrypoint — loads model once per worker process lazily via global."""
    global _WORKER_ENGINE
    english = parse_file(RES / "values/strings.xml")
    order = list(english.keys())
    if "_WORKER_ENGINE" not in globals() or _WORKER_ENGINE is None:
        _WORKER_ENGINE = load_engine(ensure_model())
    translator, sp = _WORKER_ENGINE
    translate_locale(folder, english, order, batch_size, translator, sp)


_WORKER_ENGINE = None


if __name__ == "__main__":
    main()
