"""Local-only HTTP endpoint; put a TLS reverse proxy in front for remote clients."""
import fcntl
import hashlib
import hmac
import http.server
import json
import os
import re
import threading
from urllib.parse import parse_qs, urlsplit
from engine import Engine, Provider, LIMIT, wire


class RequestError(Exception):
    def __init__(self, status, message):
        self.status = status
        self.message = message


class Handler(http.server.BaseHTTPRequestHandler):
    server_version = "OrbitWorkflows"
    sys_version = ""

    def setup(self):
        super().setup()
        self.connection.settimeout(8)

    def log_message(self, *_):
        # No bearer, webhook body, query parameters or result contents in stdout.
        return

    def reply(self, status, body):
        data = wire(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def body(self):
        if self.headers.get("Transfer-Encoding"):
            raise RequestError(400, "Transferencia no admitida")
        try:
            size = int(self.headers.get("Content-Length", "-1"))
        except ValueError:
            raise RequestError(400, "Longitud inválida") from None
        if not 0 < size <= LIMIT:
            raise RequestError(413, "Solicitud demasiado grande o vacía")
        body = self.rfile.read(size)
        if len(body) != size:
            raise RequestError(400, "Solicitud incompleta")
        return body

    @staticmethod
    def decode(raw):
        body = json.loads(raw)
        if not isinstance(body, dict):
            raise RequestError(400, "Se esperaba JSON")
        return body

    def check_bearer(self):
        raw = self.headers.get("Authorization", "").encode()
        if not hmac.compare_digest(raw, self.server.auth):
            raise RequestError(401, "No autorizado")

    def event(self, source):
        secret = self.server.hooks.get(source)
        if not secret:
            raise RequestError(404, "Disparador no configurado")
        body = self.body()
        stamp = self.headers.get("X-Orbit-Timestamp", "")
        if not re.fullmatch(r"[0-9]{10}", stamp) or abs(self.server.engine.now() - int(stamp)) > 300:
            raise RequestError(401, "Evento vencido")
        signature = hmac.new(secret, stamp.encode() + b"." + body, hashlib.sha256).hexdigest()
        if not hmac.compare_digest(("sha256=" + signature).encode(), self.headers.get("X-Orbit-Signature", "").encode()):
            raise RequestError(401, "Firma inválida")
        data = self.decode(body)
        return self.server.engine.accept_event(source, data["type"], data["id"], data.get("summary", ""))

    def dispatch(self, method):
        p = urlsplit(self.path)
        route, engine = p.path, self.server.engine
        match = re.fullmatch(r"/v1/hooks/([a-z0-9][a-z0-9_-]{0,47})", route)
        if method == "POST" and match:
            return 202, self.event(match[1])
        self.check_bearer()
        if method == "GET":
            if route == "/v1/revisions":
                return 200, {"revisions": engine.revisions()}
            if route == "/v1/subscriptions":
                return 200, {"subscriptions": engine.subscriptions()}
            if route == "/v1/history":
                since = int(parse_qs(p.query).get("since", ["0"])[0])
                boundary = min(engine.now(), max(0, since))
                rows = engine.history(boundary)
                return 200, {"runs": rows, "counts": {
                    state: sum(row["status"] == state for row in rows)
                    for state in ("done", "failed", "approval", "queued", "running", "expired", "cancelled")}}
            match = re.fullmatch(r"/v1/revisions/([0-9a-f]{64})", route)
            if match:
                return 200, {"id": match[1], "graph": engine.revision(match[1])}
            match = re.fullmatch(r"/v1/runs/([0-9a-f]{32})/output", route)
            if match:
                return 200, engine.output(match[1], parse_qs(p.query).get("node", [""])[0])
        if method == "POST":
            data = self.decode(self.body())
            if route == "/v1/revisions":
                return 201, engine.publish(data["graph"])
            if route == "/v1/runs":
                return 202, engine.schedule(data["revision"], data.get("request", ""), data["due"],
                                            data["deadline"], data["budgetMicros"], data["key"])
            if route == "/v1/subscriptions":
                if data["source"] not in self.server.hooks:
                    raise RequestError(400, "Configura un secreto de webhook para esa fuente")
                engine.subscribe(data["source"], data["event"], data["revision"], data["budgetMicros"], data["enabled"])
                return 200, {"ok": True}
            match = re.fullmatch(r"/v1/runs/([0-9a-f]{32})/(approval|cancel)", route)
            if match:
                if match[2] == "cancel":
                    engine.cancel(match[1])
                else:
                    engine.approve(match[1], data["accepted"])
                return 200, {"ok": True}
        raise RequestError(404, "Ruta no encontrada")

    def handle_method(self, method):
        try:
            status, result = self.dispatch(method)
            self.reply(status, result)
        except RequestError as e:
            self.reply(e.status, {"error": e.message})
        except ValueError as e:
            message = str(e) if type(e) is ValueError and e.args else "Datos no válidos"
            # Intentional domain messages only; never echo malformed payload, body, or credentials.
            if not message or message[0].isascii() and message.startswith(("invalid literal", "NaN")):
                message = "Datos no válidos"
            self.reply(400, {"error": message[:180]})
        except (KeyError, TypeError, UnicodeError, OverflowError):
            self.reply(400, {"error": "Datos no válidos"})
        except (BrokenPipeError, ConnectionResetError, TimeoutError):
            pass
        except Exception:
            self.reply(500, {"error": "Error interno"})

    def do_GET(self):
        self.handle_method("GET")

    def do_POST(self):
        self.handle_method("POST")


class Server(http.server.ThreadingHTTPServer):
    daemon_threads = True
    request_queue_size = 16

    def __init__(self, address, engine, token, hooks):
        self.engine = engine
        self.auth = ("Bearer " + token).encode()
        self.hooks = {k: v.encode() for k, v in hooks.items()}
        self.slots = threading.BoundedSemaphore(16)
        super().__init__(address, Handler)

    def process_request(self, request, address):
        if not self.slots.acquire(blocking=False):
            self.shutdown_request(request)
            return
        try:
            super().process_request(request, address)
        except BaseException:
            self.slots.release()
            raise

    def process_request_thread(self, request, address):
        try:
            super().process_request_thread(request, address)
        finally:
            self.slots.release()


def main():
    os.umask(0o077)
    token = os.environ["ORBIT_SERVER_TOKEN"]
    if not re.fullmatch(r"[A-Za-z0-9_-]{32,160}", token):
        raise SystemExit("ORBIT_SERVER_TOKEN must be an unpredictable URL-safe token")
    hooks = json.loads(os.environ.get("ORBIT_HOOK_SECRETS", "{}"))
    if not isinstance(hooks, dict) or not all(re.fullmatch(r"[a-z0-9][a-z0-9_-]{0,47}", k)
           and isinstance(v, str) and len(v) >= 32 and v != token for k, v in hooks.items()):
        raise SystemExit("Invalid hook configuration")
    path = os.path.abspath(os.environ.get("ORBIT_DB", "orbit-workflows.sqlite"))
    with open(path + ".runner-lock", "a", encoding="utf-8") as lease:
        fcntl.flock(lease, fcntl.LOCK_EX | fcntl.LOCK_NB)
        provider = Provider(json.loads(os.environ.get("ORBIT_CALL_RESERVES", "{}")),
                            os.environ.get("ORBIT_OPENROUTER_KEY", ""), os.environ.get("ORBIT_TAVILY_KEY", ""))
        engine = Engine(path, provider)
        engine.recover()
        stop = threading.Event()

        def work():
            while not stop.is_set():
                try:
                    if not engine.tick():
                        stop.wait(1)
                except Exception:
                    stop.wait(3)

        worker = threading.Thread(target=work, daemon=True)
        worker.start()
        with Server(("127.0.0.1", int(os.environ.get("ORBIT_PORT", "8787"))), engine, token, hooks) as service:
            try:
                service.serve_forever()
            except KeyboardInterrupt:
                pass
            finally:
                stop.set()
                worker.join(timeout=25)


if __name__ == "__main__":
    main()
