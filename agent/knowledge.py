"""BGE embeddings and cosine retrieval through the Milvus client."""
import hashlib
import json
import os
from pathlib import Path
from threading import RLock

from fastembed import TextEmbedding
from pymilvus import MilvusClient

MODEL = "BAAI/bge-small-zh-v1.5"


class Knowledge:
    def __init__(self):
        self.lock = RLock()
        self.model = None
        self.client = None
        self.ready = set()

    def connect(self):
        if self.client is None:
            uri = os.getenv("ECHO_MILVUS_URI", "data/knowledge.db")
            if uri.endswith(".db") and "://" not in uri:
                Path(uri).parent.mkdir(parents=True, exist_ok=True)
            self.client = MilvusClient(uri=uri, token=os.getenv("ECHO_MILVUS_TOKEN", ""), timeout=4)
        if self.model is None:
            self.model = TextEmbedding(MODEL, cache_dir=os.getenv("ECHO_EMBED_CACHE", "data/embeddings"), threads=2)

    def index(self, policies):
        if not policies:
            raise ValueError("知识库为空")
        data = sorted(policies, key=lambda p: p["id"])
        digest = hashlib.sha256(json.dumps([MODEL, data], sort_keys=True).encode()).hexdigest()[:24]
        collection = "echo_policy_" + digest
        with self.lock:
            self.connect()
            if collection in self.ready:
                return collection
            if not self.client.has_collection(collection_name=collection, timeout=4):
                self.client.create_collection(collection_name=collection, dimension=512,
                    primary_field_name="id", id_type="string", max_length=40, metric_type="COSINE", timeout=8)
            texts = [p["title"] + "：" + p["keywords"] + "。" + p["body"] for p in data]
            rows = [{"id": p["id"], "vector": vector.tolist(), "title": p["title"], "excerpt": p["body"]}
                    for p, vector in zip(data, self.model.passage_embed(texts), strict=True)]
            self.client.upsert(collection_name=collection, data=rows, timeout=8)
            # Milvus Lite reopens an existing collection in the released state.
            self.client.load_collection(collection_name=collection, timeout=8)
            self.ready.add(collection)
            return collection

    def search(self, collection, query):
        with self.lock:
            vector = next(self.model.query_embed(query)).tolist()
            groups = self.client.search(collection_name=collection, data=[vector], limit=3,
                search_params={"metric_type": "COSINE"}, output_fields=["title", "excerpt"], timeout=6)
        return [{"id": hit["id"], "title": hit["entity"]["title"], "excerpt": hit["entity"]["excerpt"],
                 "score": round(float(hit["distance"]), 4)} for hit in groups[0] if hit["distance"] >= 0.30]
