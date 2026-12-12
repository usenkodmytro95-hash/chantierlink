#!/usr/bin/env python3
"""End-to-end test against a running server with seeded accounts.
Usage: DEMO_PASSWORD=... python3 tests/e2e.py [url]   (use a disposable database)."""
import json, os, sys, urllib.error, urllib.parse, urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect)


def call(path, form=None, token=None):
    data = urllib.parse.urlencode(form).encode() if form is not None else None
    request = urllib.request.Request(BASE + path, data=data)
    if token:
        request.add_header("Authorization", "Bearer " + token)
    try:
        with opener.open(request) as response:
            return response.status, response.read().decode()
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()


def check(label, condition):
    print(("OK   " if condition else "FAIL ") + label)
    if not condition:
        sys.exit(1)


def login(name):
    status, body = call("/api/login", {"login": name, "password": os.environ["DEMO_PASSWORD"]})
    check(f"login {name}", status == 200)
    return json.loads(body)["token"]


status, body = call("/")
check("public form, no script", status == 200 and "<script" not in body.lower())
check("empty form rejected", call("/request", {})[0] == 422)
check("client request saved", call("/request", {
    "client_name": "Client <Demo>", "contact": "client@example.org",
    "address": "1 Example Street", "description": "Install a wooden floor"})[0] == 303)
check("wrong password rejected", call("/api/login", {"login": "manager", "password": "x" * 12})[0] == 401)
check("no token rejected", call("/api/tasks")[0] == 401)

manager, paul, ines = login("manager"), login("paul"), login("ines")
request_id = json.loads(call("/api/requests", token=manager)[1])[0]["id"]
workers = json.loads(call("/api/workers", token=manager)[1])
paul_id = next(w["id"] for w in workers if w["name"].startswith("Paul"))
task = {"request_id": request_id, "worker_id": paul_id, "title": "Floor installation",
        "work_date": "2030-01-15", "hours": "8", "hourly_rate": "35,5", "materials": "420"}

check("worker cannot create a task", call("/api/tasks", task, paul)[0] == 403)
check("worker cannot read client requests", call("/api/requests", token=paul)[0] == 403)
check("impossible date rejected", call("/api/tasks", {**task, "work_date": "2030-02-31"}, manager)[0] == 422)
status, body = call("/api/tasks", task, manager)
check("organizer creates a task", status == 200)
task_id = json.loads(body)["id"]

mine = [t for t in json.loads(call("/api/tasks", token=paul)[1]) if t["id"] == task_id]
check("worker sees the task without prices", len(mine) == 1 and "cost" not in mine[0] and "hourly_rate" not in mine[0])
check("other worker does not see it", all(t["id"] != task_id for t in json.loads(call("/api/tasks", token=ines)[1])))
progress = f"/api/tasks/{task_id}/progress"
respond = f"/api/tasks/{task_id}/respond"
check("no progress before acceptance", call(progress, {"progress": "50"}, paul)[0] == 409)
check("other worker cannot accept", call(respond, {"answer": "accepted"}, ines)[0] == 409)
check("worker accepts", call(respond, {"answer": "accepted"}, paul)[0] == 200)
check("cannot answer twice", call(respond, {"answer": "declined"}, paul)[0] == 409)
check("progress above 100 rejected", call(progress, {"progress": "150"}, paul)[0] == 422)
check("task finished", call(progress, {"progress": "100"}, paul)[0] == 200)
seen = next(t for t in json.loads(call("/api/tasks", token=manager)[1]) if t["id"] == task_id)
check("organizer sees status and cost", seen["status"] == "done" and float(seen["cost"]) == 704.0)
