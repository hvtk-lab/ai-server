"""Run the extracted distribution against an isolated database on loopback."""

import json
import socket
import subprocess
import sys
import tempfile
import time
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import ProxyHandler, build_opener


def check_health(server, port):
    client = build_opener(ProxyHandler({}))
    url = f"http://127.0.0.1:{port}/health"
    deadline = time.monotonic() + 30
    while time.monotonic() < deadline:
        if server.poll() is not None:
            sys.exit(f"Server exited during startup (code {server.returncode})")
        try:
            response = client.open(url, timeout=2)
        except HTTPError as error:
            sys.exit(f"Health check failed: {error}")
        except OSError:
            time.sleep(0.5)
            continue
        with response:
            body = json.load(response)
            if response.status != 200 or body.get("status") != "ok":
                sys.exit(f"Unexpected health response: {response.status} {body}")
            print(f"GET /health returned {response.status} {body}")
            return
    sys.exit("Server did not become healthy within 30 seconds")


def main():
    launcher = Path(sys.argv[1]).resolve(strict=True)
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]

    with tempfile.TemporaryDirectory() as work:
        command = [launcher, "--port", str(port), "--db", str(Path(work) / "smoke.db")]
        server = subprocess.Popen(command, cwd=work)
        try:
            check_health(server, port)
        finally:
            server.terminate()
            try:
                server.wait(timeout=5)
            except subprocess.TimeoutExpired:
                server.kill()
                server.wait()


if __name__ == "__main__":
    main()
