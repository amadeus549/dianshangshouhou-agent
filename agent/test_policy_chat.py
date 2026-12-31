import json
import unittest
from types import SimpleNamespace

from policy_chat import build_policy_graph


class PolicyGraphTest(unittest.TestCase):
    def run_graph(self, citation_ids, hits=None):
        evidence = [{"id": "KB-002", "title": "质量换货", "excerpt": "提供故障凭证。"}]
        knowledge = SimpleNamespace(index=lambda policies: "policies", search=lambda collection, query: hits if hits is not None else evidence)
        model = SimpleNamespace(invoke=lambda messages: SimpleNamespace(text=json.dumps({
            "answer": "请提供故障凭证。", "citationIds": citation_ids,
        })))
        graph = build_policy_graph(knowledge, lambda: model)
        return graph.invoke({"question": "需要什么材料？", "previous_questions": ["如何质量换货？"], "policies": evidence})

    def test_keeps_only_validated_policy_identifiers(self):
        answer = self.run_graph(["KB-002", "KB-002"])["verified"]
        self.assertEqual(answer.citationIds, ["KB-002"])

    def test_rejects_invented_citation(self):
        with self.assertRaisesRegex(ValueError, "invalid policy citation"):
            self.run_graph(["KB-000"])

    def test_missing_evidence_signals_java_fallback(self):
        with self.assertRaisesRegex(ValueError, "no vector policy evidence"):
            self.run_graph([], hits=[])
