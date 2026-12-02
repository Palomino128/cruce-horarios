# -*- coding: utf-8 -*-
r"""
Captura automatizada de evidencias UI responsivas (Escritorio 1366x768, Tablet 768x1024 y Móvil 390x844)
contra el servidor local (http://localhost:8082 o http://localhost:4200) usando Chrome/Edge Headless + CDP.
No requiere librerías externas (solo biblioteca estándar de Python).

Uso:
    python scripts/capturar_responsivo.py
"""

import base64
import hashlib
import json
import os
import socket
import struct
import subprocess
import tempfile
import time
import urllib.request

ROOT_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT_DIR, "docs", "figuras_v6")
BASE_URL = os.environ.get("UTP_UI_URL", "http://localhost:8082")
API_URL = os.environ.get("UTP_API_URL", "http://localhost:8082/api")
CDP_PORT = 9233


def load_env_password():
    pwd = os.environ.get("DEFAULT_USER_PASSWORD", "").strip()
    if pwd:
        return pwd
    env_path = os.path.join(ROOT_DIR, ".env")
    if os.path.exists(env_path):
        with open(env_path, encoding="utf-8") as fh:
            for line in fh:
                line = line.strip()
                if line.startswith("DEFAULT_USER_PASSWORD="):
                    return line.split("=", 1)[1].strip().strip('"').strip("'")
    return ""


def find_browser():
    candidates = [
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
    ]
    for path in candidates:
        if os.path.exists(path):
            return path
    raise RuntimeError("No se encontró Microsoft Edge ni Google Chrome instalado.")


def api_login(codigo, password):
    payload = json.dumps({"codigo": codigo, "password": password}).encode("utf-8")
    req = urllib.request.Request(
        f"{API_URL}/auth/login",
        data=payload,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=15) as resp:
        return json.loads(resp.read().decode("utf-8"))


class SimpleCDPClient:
    """Cliente WebSocket mínimo RFC 6455 sobre localhost para Chrome DevTools Protocol."""

    def __init__(self, ws_url):
        without_proto = ws_url.replace("ws://", "")
        host_port, path = without_proto.split("/", 1)
        host, port = host_port.split(":")
        self.sock = socket.create_connection((host, int(port)), timeout=20)
        key = base64.b64encode(os.urandom(16)).decode("ascii")
        handshake = (
            f"GET /{path} HTTP/1.1\r\n"
            f"Host: {host_port}\r\n"
            f"Upgrade: websocket\r\n"
            f"Connection: Upgrade\r\n"
            f"Sec-WebSocket-Key: {key}\r\n"
            f"Sec-WebSocket-Version: 13\r\n\r\n"
        )
        self.sock.sendall(handshake.encode("ascii"))
        resp = b""
        while b"\r\n\r\n" not in resp:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise RuntimeError("Conexión CDP cerrada durante handshake.")
            resp += chunk
        self._msg_id = 0

    def _send_frame(self, text):
        data = text.encode("utf-8")
        mask = os.urandom(4)
        header = bytearray([0x81])
        length = len(data)
        if length < 126:
            header.append(0x80 | length)
        elif length < 65536:
            header.append(0x80 | 126)
            header.extend(struct.pack("!H", length))
        else:
            header.append(0x80 | 127)
            header.extend(struct.pack("!Q", length))
        header.extend(mask)
        masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
        self.sock.sendall(bytes(header) + masked)

    def _recv_exact(self, n):
        buf = bytearray()
        while len(buf) < n:
            chunk = self.sock.recv(n - len(buf))
            if not chunk:
                raise RuntimeError("Conexión CDP cerrada inesperadamente.")
            buf.extend(chunk)
        return bytes(buf)

    def _recv_frame(self):
        b1, b2 = self._recv_exact(2)
        opcode = b1 & 0x0F
        masked = bool(b2 & 0x80)
        length = b2 & 0x7F
        if length == 126:
            length = struct.unpack("!H", self._recv_exact(2))[0]
        elif length == 127:
            length = struct.unpack("!Q", self._recv_exact(8))[0]
        mask = self._recv_exact(4) if masked else b""
        payload = self._recv_exact(length)
        if masked:
            payload = bytes(b ^ mask[i % 4] for i, b in enumerate(payload))
        if opcode == 0x8:
            raise RuntimeError("Frame CLOSE recibido desde CDP.")
        return payload.decode("utf-8", errors="replace")

    def call(self, method, params=None):
        self._msg_id += 1
        req_id = self._msg_id
        self._send_frame(json.dumps({"id": req_id, "method": method, "params": params or {}}))
        while True:
            raw = self._recv_frame()
            msg = json.loads(raw)
            if msg.get("id") == req_id:
                if "error" in msg:
                    raise RuntimeError(f"Error CDP en {method}: {msg['error']}")
                return msg.get("result", {})

    def close(self):
        try:
            self.sock.close()
        except Exception:
            pass


def wait_for_cdp(port, timeout=15):
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            with urllib.request.urlopen(f"http://127.0.0.1:{port}/json", timeout=2) as r:
                targets = json.loads(r.read().decode("utf-8"))
                for t in targets:
                    if t.get("type") == "page" and "webSocketDebuggerUrl" in t:
                        return t["webSocketDebuggerUrl"]
        except Exception:
            time.sleep(0.4)
    raise RuntimeError("No se pudo conectar al puerto CDP del navegador headless.")


def capture_view(cdp, url, width, height, mobile, out_file, sesion_json=None, wait_sec=3.0):
    cdp.call(
        "Emulation.setDeviceMetricsOverride",
        {
            "width": width,
            "height": height,
            "deviceScaleFactor": 1,
            "mobile": mobile,
        },
    )
    if sesion_json is not None:
        js = f"sessionStorage.setItem('sesion_horarios_utp', {json.dumps(json.dumps(sesion_json))});"
        cdp.call("Runtime.evaluate", {"expression": js})
    else:
        cdp.call("Runtime.evaluate", {"expression": "sessionStorage.removeItem('sesion_horarios_utp');"})

    cdp.call("Page.navigate", {"url": url})
    time.sleep(wait_sec)
    res = cdp.call("Page.captureScreenshot", {"format": "png"})
    img_bytes = base64.b64decode(res["data"])
    out_path = os.path.join(OUT_DIR, out_file)
    with open(out_path, "wb") as fh:
        fh.write(img_bytes)
    print(f"[OK] {out_file} ({width}x{height}, {len(img_bytes):,} bytes)")


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    browser = find_browser()
    pwd = load_env_password()
    if not pwd:
        raise RuntimeError("No se encontró DEFAULT_USER_PASSWORD en el entorno ni en .env.")

    print("Autenticando cuentas de prueba (DOC-101 y COORD-01)...")
    ses_doc = api_login("DOC-101", pwd)
    ses_coord = api_login("COORD-01", pwd)
    print("Tokens JWT obtenidos correctamente.")

    user_data_dir = tempfile.mkdtemp(prefix="utp_cdp_")
    proc = subprocess.Popen(
        [
            browser,
            "--headless=new",
            "--disable-gpu",
            "--no-sandbox",
            f"--remote-debugging-port={CDP_PORT}",
            f"--user-data-dir={user_data_dir}",
            f"{BASE_URL}/login",
        ],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    try:
        ws_url = wait_for_cdp(CDP_PORT)
        cdp = SimpleCDPClient(ws_url)
        cdp.call("Page.enable")
        cdp.call("Runtime.enable")
        time.sleep(2.0)

        # 1. Escritorio (1366x768)
        capture_view(cdp, f"{BASE_URL}/login", 1366, 768, False, "ui_desktop_login.png", None, 2.5)
        capture_view(cdp, f"{BASE_URL}/consulta-horario", 1366, 768, False, "ui_desktop_consulta.png", ses_doc, 4.0)
        capture_view(cdp, f"{BASE_URL}/registro-reprogramacion", 1366, 768, False, "ui_desktop_reprogramacion.png", ses_doc, 4.5)
        capture_view(cdp, f"{BASE_URL}/confirmacion", 1366, 768, False, "ui_desktop_confirmacion.png", ses_coord, 3.5)

        # 2. Tablet iPad (768x1024)
        capture_view(cdp, f"{BASE_URL}/consulta-horario", 768, 1024, True, "ui_tablet_consulta.png", ses_doc, 4.0)
        capture_view(cdp, f"{BASE_URL}/registro-reprogramacion", 768, 1024, True, "ui_tablet_reprogramacion.png", ses_doc, 4.0)

        # 3. Móvil Smartphone (390x844)
        capture_view(cdp, f"{BASE_URL}/login", 390, 844, True, "ui_mobile_login.png", None, 2.5)
        capture_view(cdp, f"{BASE_URL}/consulta-horario", 390, 844, True, "ui_mobile_consulta.png", ses_doc, 4.0)

        cdp.close()
        print("Todas las capturas responsivas fueron guardadas en:", OUT_DIR)
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=5)
        except Exception:
            proc.kill()


if __name__ == "__main__":
    main()
