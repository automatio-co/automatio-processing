"""Plays automatio.ai: answers by the words in the question and writes every request down."""
import http.server
import json

LOG = open("sent.jsonl", "a", buffering=1)
jobs = {}
RIVERS = [["Volga", 3531], ["Danube", 2850], ["Ural", 2428], ["Dnieper", 2201], ["Don", 1870], ["Caf\u00e9", None]]

# The real answer of 1 January 2027 to the question of the example BarsFromTheWeb.
REAL = [["Volga", 3530], ["Danube", 2850], ["Ural", 2428], ["Dnieper", 2290], ["Don", 1870], ["Pechora", 1809]]


class Handler(http.server.BaseHTTPRequestHandler):
    def reply(self, code, body):
        data = json.dumps(body, ensure_ascii=False).encode() if not isinstance(body, bytes) else body
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        job = jobs[self.path.split("/")[-1]]
        job["polls"] += 1
        goal = job["goal"]
        if "LOST" in goal or ("SHAKY" in goal and job["polls"] == 1):
            return self.reply(502, b"<html>bad gateway</html>")
        if job["polls"] < 2:
            return self.reply(200, {"status": "running"})
        if "ENDS" in goal:
            return self.reply(200, {"status": "failed", "result": None, "creditsSpent": 3})
        text = 'Caf\u00e9 "Zur Br\u00fccke"\nopens at 9 \u20ac.'
        if "JSON array" in goal:
            rows = REAL if "the longest first" in goal else RIVERS
            text = "I found nothing." if "NOTABLE" in goal else "```json\n" + json.dumps(rows, ensure_ascii=False) + "\n```"
        self.reply(200, {"status": "completed", "result": text, "creditsSpent": 57})

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        LOG.write(json.dumps({"key": self.headers.get("Authorization"), "path": self.path, **body}) + "\n")
        if self.headers.get("Authorization") != "Bearer test-key":
            return self.reply(401, {"error": "no"})
        if "EMPTY" in body["goal"]:
            return self.reply(402, {"error": "credits"})
        name = f"job-{len(jobs)}"
        jobs[name] = {"goal": body["goal"], "polls": 0}
        self.reply(202, {"jobId": name, "status": "running"})

    def log_message(self, *args):
        pass


http.server.ThreadingHTTPServer(("127.0.0.1", 9000), Handler).serve_forever()
