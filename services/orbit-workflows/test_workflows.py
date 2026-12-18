import hashlib
import hmac
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
import uuid
from pathlib import Path

from api import Server
from engine import Engine, ServiceError, Temporary, wire


def graph(*nodes):
    return {"title": "Turno", "nodes": list(nodes)}


def node(ident, kind="TRANSFORM", instruction="TRIM", after=(), model=""):
    return {"id": ident, "kind": kind, "instruction": instruction,
            "after": list(after), "title": ident, "stage": "Etapa", "model": model}


class Fake:
    def __init__(self):
        self.calls = 0
        self.fail = False

    def reserve(self, _):
        return 10000

    def run(self, step, value):
        self.calls += 1
        if self.fail and self.calls == 1:
            raise Temporary("Proveedor ocupado")
        return "Resultado de " + value, step["model"], 6500


class Fixture:
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.path = Path(self.tmp.name) / "test.sqlite"
        self.clock = 1800000000
        self.fake = Fake()
        self.engine = Engine(self.path, self.fake, lambda: self.clock)

    def tearDown(self):
        self.tmp.cleanup()

    def enroll(self, plan, delay=0, budget=0, key=None):
        revision = self.engine.publish(plan)["id"]
        return self.engine.schedule(revision, " texto ", self.clock + delay,
                                    self.clock + delay + 3600, budget, key or str(uuid.uuid4()))["id"]

class EngineTests(Fixture, unittest.TestCase):
    def test_schedule_survives_restart_from_same_volume(self):
        rid = self.enroll(graph(node("format")), delay=600)
        self.assertFalse(self.engine.tick())
        self.clock += 600
        self.engine = Engine(self.path, self.fake, lambda: self.clock)
        self.engine.recover()
        self.assertTrue(self.engine.tick())
        run = self.engine.history()[0]
        self.assertEqual((run["id"], run["status"]), (rid, "done"))
        self.assertEqual(self.engine.output(rid, "format")["output"], "texto")

    def test_retries_budget_and_resume_without_repeating_first_step(self):
        self.fake.fail = True
        rid = self.enroll(graph(node("first"), node("second", "MODEL", "Resume", ("first",), "test/model")), budget=20000)
        self.assertTrue(self.engine.tick())
        self.assertEqual(self.engine.history()[0]["status"], "queued")
        self.assertFalse(self.engine.tick())
        self.clock += 30
        self.assertTrue(self.engine.tick())
        run = self.engine.history()[0]
        self.assertEqual((run["status"], run["reserved"]), ("done", 20000))
        self.assertEqual(self.engine.output(rid, "second")["model"], "test/model")
        self.assertEqual(self.fake.calls, 2)

    def test_mobile_retry_returns_same_run_even_after_window(self):
        rev = self.engine.publish(graph(node("first")))["id"]
        key = str(uuid.uuid4())
        first = self.engine.schedule(rev, "", self.clock, self.clock + 30, 0, key)
        self.clock += 120
        retry = self.engine.schedule(rev, "", self.clock - 120, self.clock - 90, 0, key)
        self.assertEqual(first["id"], retry["id"])
        self.assertTrue(retry["duplicate"])

    def test_budget_gate_precedes_provider_calls(self):
        self.enroll(graph(node("a", "MODEL", "Resume", (), "test/model")), budget=9999)
        self.engine.tick()
        self.assertEqual(self.fake.calls, 0)
        self.assertEqual(self.engine.history()[0]["status"], "failed")

    def test_subflow_pinned_and_approval(self):
        child = self.engine.publish(graph(node("trim")))["id"]
        rid = self.enroll(graph(node("parse", "SUBFLOW", child), node("review", "APPROVAL", "Revisar", ("parse",)),
                                node("after", instruction="UPPERCASE", after=("review",))))
        self.engine.tick()
        self.assertEqual(self.engine.history()[0]["status"], "approval")
        self.assertEqual(self.engine.output(rid, "parse/trim")["output"], "texto")
        self.engine.approve(rid, True)
        self.engine.tick()
        self.assertEqual(self.engine.output(rid, "after")["output"], "TEXTO")
        self.assertEqual(self.engine.history()[0]["status"], "done")

    def test_webhooks_require_known_subscription_and_deduplicate(self):
        rev = self.engine.publish(graph(node("parse")))["id"]
        self.engine.subscribe("files", "file.created", rev, 0, True)
        self.assertTrue(self.engine.accept_event("files", "status.changed", "123", "")["ignored"])
        first = self.engine.accept_event("files", "file.created", "123", "test")
        again = self.engine.accept_event("files", "file.created", "123", "changed")
        self.assertEqual(first["id"], again["id"])
        self.assertTrue(again["duplicate"])
        self.assertEqual(len(self.engine.history()), 1)

    def test_rejects_freeform_code_and_graph_cycles(self):
        with self.assertRaises(ValueError):
            self.engine.publish(graph(node("a", instruction='[{"op":"HTTP"}]')))
        with self.assertRaises(ValueError):
            self.engine.publish(graph(node("a", after=("b",)), node("b", after=("a",))))
        with self.assertRaises(ValueError):
            self.engine.publish(graph(node("a", kind="HTTP", instruction="example.org")))

    def test_ambiguous_transport_on_restart_is_not_repeated(self):
        rid = self.enroll(graph(node("remote", "MODEL", "Resume", (), "test/model")), budget=10000)
        with self.engine.db() as db:
            db.execute("UPDATE runs SET status='running' WHERE id=?", (rid,))
            db.execute("INSERT INTO steps (run,node,title,state,attempts) VALUES (?,?,?,'calling',1)",
                       (rid, "remote", "Remote"))
        self.engine.recover()
        self.assertFalse(self.engine.tick())
        self.assertEqual(self.engine.history()[0]["status"], "failed")
        self.assertEqual(self.fake.calls, 0)


class WireTests(Fixture, unittest.TestCase):
    def test_http_enrollment_auth_signed_delivery_and_report(self):
        secret, auth = "h" * 42, "s" * 42
        server = Server(("127.0.0.1", 0), self.engine, auth, {"exchange": secret})
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        port = server.server_port

        def call(path, body=None, headers=None):
            req = urllib.request.Request("http://127.0.0.1:" + str(port) + path,
                                         None if body is None else body.encode(),
                                         headers if headers is not None else {"Authorization": "Bearer " + auth})
            with urllib.request.urlopen(req, timeout=3) as r:
                import json
                return json.loads(r.read())

        try:
            with self.assertRaises(urllib.error.HTTPError) as unauthorized:
                call("/v1/history", headers={})
            self.assertEqual(unauthorized.exception.code, 401)
            rev = call("/v1/revisions", wire({"graph": graph(node("process"))}))["id"]
            call("/v1/subscriptions", wire({"source": "exchange", "event": "status.changed",
                                           "revision": rev, "budgetMicros": 0, "enabled": True}))
            payload = wire({"type": "status.changed", "id": "provider-1", "summary": "Evento auténtico"})
            stamp = str(self.clock)
            signature = hmac.new(secret.encode(), (stamp + "." + payload).encode(), hashlib.sha256).hexdigest()
            with self.assertRaises(urllib.error.HTTPError) as invalid:
                call("/v1/hooks/exchange", payload, {"X-Orbit-Timestamp": stamp, "X-Orbit-Signature": "sha256=wrong"})
            self.assertEqual(invalid.exception.code, 401)
            headers = {"X-Orbit-Timestamp": stamp, "X-Orbit-Signature": "sha256=" + signature}
            first = call("/v1/hooks/exchange", payload, headers)
            self.assertEqual(first["id"], call("/v1/hooks/exchange", payload, headers)["id"])
            self.engine.tick()
            report = call("/v1/history?since=" + str(self.clock - 5))
            self.assertEqual(report["counts"]["done"], 1)
            self.assertEqual(call("/v1/runs/" + first["id"] + "/output?node=process")["output"], "Evento auténtico")
        finally:
            server.shutdown()
            thread.join()
            server.server_close()


if __name__ == "__main__":
    unittest.main()
