"""PyCharm entry point. Reads the API key from a file when requested."""
import json
import os
from pathlib import Path

import uvicorn

ROOT = Path(__file__).resolve().parent.parent

if __name__ == "__main__":
    local = ROOT / ".runtime" / "rest-local.json"
    cfg = {}
    if local.exists():
        cfg = json.loads(local.read_text(encoding="utf-8-sig"))
        os.environ.setdefault("ECHO_AGENT_TOKEN", cfg["ECHO_AGENT_TOKEN"])
    key_file = os.getenv("ECHO_DEEPSEEK_KEY_FILE", cfg.get("ECHO_DEEPSEEK_KEY_FILE"))
    if key_file:
        os.environ["ECHO_MODEL_KEY"] = Path(key_file).read_text(encoding="utf-8-sig").strip()
        os.environ["ECHO_MODEL_URL"] = "https://api.deepseek.com"
    os.environ.setdefault("HF_HOME", str(ROOT / ".runtime" / "hf"))
    os.environ.setdefault("ECHO_EMBED_CACHE", str(ROOT / ".runtime" / "embeddings"))
    os.environ.setdefault("ECHO_MILVUS_URI", str(ROOT / "data" / "knowledge.db"))
    uvicorn.run("main:app", host=os.getenv("ECHO_AGENT_BIND", "127.0.0.1"),
                port=int(os.getenv("ECHO_AGENT_PORT", "8000")))
