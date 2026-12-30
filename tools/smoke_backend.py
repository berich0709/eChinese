#!/usr/bin/env python3
"""
eChinese 一键后端联调冒烟脚本（REQ-026，零第三方依赖，仅使用 Python 3 标准库）。

用法示例：
  python3 tools/smoke_backend.py --base-url https://14.103.84.225 --insecure
"""

from __future__ import annotations

import argparse
import http.client
import json
import secrets
import socket
import ssl
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Dict, List, Optional, Tuple


PUBLIC_ENDPOINTS: List[Tuple[str, str]] = [
    ("GET", "/health"),
    ("GET", "/v1/delivery/ping"),
    ("GET", "/v1/login-options"),
    ("GET", "/v1/catalog/courses"),
    ("GET", "/v1/catalog/paths"),
    ("GET", "/v1/discovery/public/surfaces/home_recommended?locale=id"),
    ("GET", "/v1/discovery/public/surfaces/course_catalog?locale=id"),
    ("GET", "/v1/discovery/public/surfaces/exam_center?locale=id"),
    ("GET", "/v1/discovery/public/search?q=ni&locale=id&type=all&limit=5"),
    ("GET", "/v1/cms/placements?slot=home_banner&locale=id"),
    ("GET", "/v1/cms/placements?slot=courses_hero&locale=id"),
    ("GET", "/v1/cms/placements?slot=exams_hero&locale=id"),
    ("GET", "/v1/cms/notifications?locale=id"),
    ("GET", "/v1/cms/pages/privacy?locale=id"),
    ("GET", "/v1/cms/pages/terms?locale=id"),
    ("GET", "/v1/exam/public/exams"),
    ("GET", "/v1/learning/placement/active"),
    ("GET", "/v1/learning/speaking/scenarios"),
]

AUTHED_ENDPOINTS: List[Tuple[str, str]] = [
    ("GET", "/v1/me"),
    ("GET", "/v1/me/profile"),
    ("GET", "/v1/me/sessions"),
    ("GET", "/v1/me/login-history"),
    ("GET", "/v1/me/consents"),
    ("GET", "/v1/me/capabilities"),
    ("GET", "/v1/me/resource-capabilities"),
    ("GET", "/v1/discovery/surfaces/course_catalog?locale=id"),
    ("GET", "/v1/discovery/surfaces/exam_center?locale=id"),
    ("GET", "/v1/learning/paths/active"),
    ("GET", "/v1/learning/overview"),
    ("GET", "/v1/learning/mistakes"),
    ("GET", "/v1/learning/review/summary"),
    ("GET", "/v1/learning/review/queue"),
    ("GET", "/v1/learning/vocab?subject=zh"),
    ("GET", "/v1/learning/ai/quota"),
    ("GET", "/v1/exam/exams"),
    ("GET", "/v1/exam/attempts"),
    ("GET", "/v1/ai/availability?scenarios=step.after-answer,text.sentence"),
]


@dataclass
class ProbeResult:
    group: str
    method: str
    path: str
    status: int
    category: str
    duration_ms: int
    code: str
    request_id: str
    note: str = ""


def build_ssl_context(insecure: bool) -> ssl.SSLContext:
    if insecure:
        ctx = ssl.create_default_context()
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
        return ctx
    return ssl.create_default_context()


def classify(status: int) -> str:
    if 200 <= status < 300:
        return "PASS"
    if status == 404:
        return "NOT_DEPLOYED(404)"
    if status == 403:
        return "VERIFY_REQUIRED(403)"
    return "FAIL"


def extract_problem_fields(body_bytes: bytes) -> Tuple[str, str]:
    if not body_bytes:
        return "", ""
    try:
        parsed = json.loads(body_bytes.decode("utf-8", errors="replace"))
    except Exception:
        return "", ""
    if not isinstance(parsed, dict):
        return "", ""
    code = str(parsed.get("code") or "")
    req_id = str(parsed.get("requestId") or parsed.get("request_id") or "")
    return code, req_id


def header_ci(headers: Dict[str, str], name: str) -> str:
    target = name.lower()
    for k, v in headers.items():
        if k.lower() == target:
            return v.strip()
    return ""


def extract_auth_token(raw_headers: List[Tuple[str, str]]) -> Optional[str]:
    for k, v in raw_headers:
        if k.lower() == "set-auth-token" and v.strip():
            return v.strip()
    for k, v in raw_headers:
        if k.lower() != "set-cookie":
            continue
        for seg in v.split(";"):
            part = seg.strip()
            for name in ("learn.session_token=", "__Secure-learn.session_token="):
                if part.startswith(name):
                    val = part[len(name):].strip()
                    if val:
                        return urllib.parse.unquote(val)
    return None


def http_request(
    base_url: str,
    method: str,
    path: str,
    ssl_ctx: ssl.SSLContext,
    timeout: float,
    headers: Optional[Dict[str, str]] = None,
    json_body: Optional[dict] = None,
) -> Tuple[int, List[Tuple[str, str]], bytes, int, str]:
    url = base_url.rstrip("/") + path
    req_headers: Dict[str, str] = {"Accept": "application/json"}
    if headers:
        req_headers.update(headers)
    data = None
    if json_body is not None:
        data = json.dumps(json_body).encode("utf-8")
        req_headers["Content-Type"] = "application/json"

    req = urllib.request.Request(url, data=data, headers=req_headers, method=method)
    t0 = time.monotonic()
    try:
        with urllib.request.urlopen(req, timeout=timeout, context=ssl_ctx) as resp:
            status = resp.getcode()
            raw_headers = list(resp.headers.items())
            body = resp.read(65_536)
            elapsed_ms = int((time.monotonic() - t0) * 1000)
            return status, raw_headers, body, elapsed_ms, ""
    except urllib.error.HTTPError as err:
        status = err.code
        raw_headers = list(err.headers.items()) if err.headers else []
        try:
            body = err.read(65_536)
        except Exception:
            body = b""
        elapsed_ms = int((time.monotonic() - t0) * 1000)
        return status, raw_headers, body, elapsed_ms, ""
    except Exception as exc:
        elapsed_ms = int((time.monotonic() - t0) * 1000)
        return 0, [], b"", elapsed_ms, f"{type(exc).__name__}: {exc}"


def probe_endpoint(
    group: str,
    base_url: str,
    method: str,
    path: str,
    ssl_ctx: ssl.SSLContext,
    timeout: float,
    token: Optional[str] = None,
    json_body: Optional[dict] = None,
    extra_headers: Optional[Dict[str, str]] = None,
) -> ProbeResult:
    headers: Dict[str, str] = {}
    if extra_headers:
        headers.update(extra_headers)
    if token:
        headers["Authorization"] = f"Bearer {token}"
    status, raw_headers, body, elapsed_ms, err_note = http_request(
        base_url=base_url,
        method=method,
        path=path,
        ssl_ctx=ssl_ctx,
        timeout=timeout,
        headers=headers,
        json_body=json_body,
    )
    hmap = {k: v for k, v in raw_headers}
    body_code, body_req_id = extract_problem_fields(body)
    req_id = header_ci(hmap, "X-Request-Id") or header_ci(hmap, "X-Correlation-Id") or body_req_id
    category = classify(status) if status > 0 else "FAIL"
    code = body_code or ("network_error" if status == 0 else "")
    return ProbeResult(
        group=group,
        method=method,
        path=path,
        status=status,
        category=category,
        duration_ms=elapsed_ms,
        code=code,
        request_id=req_id,
        note=err_note,
    )


def register_ephemeral_account(
    base_url: str,
    ssl_ctx: ssl.SSLContext,
    timeout: float,
) -> Tuple[ProbeResult, Optional[str]]:
    nonce = f"{int(time.time())}-{secrets.token_hex(4)}"
    email = f"smoke.{nonce}@echinese.test"
    password = f"Smk!{secrets.token_hex(8)}9A"
    payload = {
        "email": email,
        "password": password,
        "name": f"Smoke {nonce[-4:]}",
    }
    status, raw_headers, body, elapsed_ms, err_note = http_request(
        base_url=base_url,
        method="POST",
        path="/v1/auth/sign-up/email",
        ssl_ctx=ssl_ctx,
        timeout=timeout,
        json_body=payload,
    )
    hmap = {k: v for k, v in raw_headers}
    body_code, body_req_id = extract_problem_fields(body)
    req_id = header_ci(hmap, "X-Request-Id") or header_ci(hmap, "X-Correlation-Id") or body_req_id
    token = extract_auth_token(raw_headers) if 200 <= status < 300 else None
    category = "PASS" if (200 <= status < 300 and token) else classify(status) if status > 0 else "FAIL"
    note = err_note
    if 200 <= status < 300 and not token:
        category = "FAIL"
        note = "missing set-auth-token"
    result = ProbeResult(
        group="auth",
        method="POST",
        path="/v1/auth/sign-up/email",
        status=status,
        category=category,
        duration_ms=elapsed_ms,
        code=body_code or ("" if token else "no_token"),
        request_id=req_id,
        note=note,
    )
    return result, token


def probe_sse_stream(
    base_url: str,
    token: str,
    ssl_ctx: ssl.SSLContext,
    sse_seconds: float,
) -> ProbeResult:
    parsed = urllib.parse.urlparse(base_url)
    scheme = parsed.scheme.lower()
    host = parsed.hostname or ""
    port = parsed.port or (443 if scheme == "https" else 80)
    prefix = parsed.path.rstrip("/")
    path = f"{prefix}/v1/events/stream"
    t0 = time.monotonic()
    conn: Optional[http.client.HTTPConnection] = None
    try:
        if scheme == "https":
            conn = http.client.HTTPSConnection(host, port, timeout=sse_seconds, context=ssl_ctx)
        else:
            conn = http.client.HTTPConnection(host, port, timeout=sse_seconds)
        conn.request(
            "GET",
            path,
            headers={
                "Authorization": f"Bearer {token}",
                "Accept": "text/event-stream",
                "Cache-Control": "no-cache",
            },
        )
        resp = conn.getresponse()
        status = resp.status
        req_id = (resp.getheader("X-Request-Id") or resp.getheader("X-Correlation-Id") or "").strip()
        if not (200 <= status < 300):
            body = resp.read(16_384)
            body_code, body_req_id = extract_problem_fields(body)
            elapsed_ms = int((time.monotonic() - t0) * 1000)
            return ProbeResult(
                group="authed",
                method="GET",
                path="/v1/events/stream",
                status=status,
                category=classify(status),
                duration_ms=elapsed_ms,
                code=body_code,
                request_id=req_id or body_req_id,
            )

        # Read up to sse_seconds to confirm stream stays open / emits initial SSE frame.
        deadline = time.monotonic() + sse_seconds
        received = bytearray()
        if conn.sock is not None:
            conn.sock.settimeout(min(1.0, sse_seconds))
        while time.monotonic() < deadline and len(received) < 2048:
            try:
                chunk = resp.read1(512) if hasattr(resp, "read1") else resp.read(64)
                if not chunk:
                    break
                received.extend(chunk)
                if b"event: connected" in received or b"\n\n" in received:
                    break
            except socket.timeout:
                break
        elapsed_ms = int((time.monotonic() - t0) * 1000)
        text = received.decode("utf-8", errors="replace")
        code = "sse_connected" if "connected" in text else "sse_open"
        return ProbeResult(
            group="authed",
            method="GET",
            path="/v1/events/stream",
            status=status,
            category="PASS",
            duration_ms=elapsed_ms,
            code=code,
            request_id=req_id,
        )
    except Exception as exc:
        elapsed_ms = int((time.monotonic() - t0) * 1000)
        return ProbeResult(
            group="authed",
            method="GET",
            path="/v1/events/stream",
            status=0,
            category="FAIL",
            duration_ms=elapsed_ms,
            code=type(exc).__name__,
            request_id="",
            note=str(exc),
        )
    finally:
        if conn is not None:
            try:
                conn.close()
            except Exception:
                pass


def print_table(results: List[ProbeResult], base_url: str) -> None:
    print(f"Target: {base_url}")
    headers = ("GROUP", "METHOD", "PATH", "STATUS", "RESULT", "MS", "CODE", "REQUEST_ID")
    rows = [
        (
            r.group,
            r.method,
            r.path,
            str(r.status) if r.status > 0 else "ERR",
            r.category,
            f"{r.duration_ms}ms",
            r.code or "-",
            r.request_id or "-",
        )
        for r in results
    ]
    widths = [len(h) for h in headers]
    for row in rows:
        for i, cell in enumerate(row):
            widths[i] = max(widths[i], len(cell))

    fmt = "  ".join(f"{{:<{w}}}" for w in widths)
    sep = "  ".join("-" * w for w in widths)
    print(fmt.format(*headers))
    print(sep)
    for row in rows:
        print(fmt.format(*row))

    counts: Dict[str, int] = {}
    for r in results:
        counts[r.category] = counts.get(r.category, 0) + 1
    summary_parts = [f"{k}={counts.get(k, 0)}" for k in ("PASS", "NOT_DEPLOYED(404)", "VERIFY_REQUIRED(403)", "FAIL")]
    print(sep)
    print(f"Total={len(results)} | " + " | ".join(summary_parts))
    for r in results:
        if r.note:
            print(f"  [note] {r.method} {r.path}: {r.note}")


def parse_args(argv: List[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="eChinese backend smoke probe (stdlib only).")
    parser.add_argument(
        "--base-url",
        default="https://14.103.84.225",
        help="Backend base URL (default: https://14.103.84.225)",
    )
    parser.add_argument(
        "--insecure",
        action="store_true",
        help="Disable TLS certificate & hostname verification (for self-signed IP certificates).",
    )
    parser.add_argument(
        "--timeout",
        type=float,
        default=10.0,
        help="Per-request timeout in seconds (default: 10.0).",
    )
    parser.add_argument(
        "--sse-seconds",
        type=float,
        default=3.0,
        help="Max duration to hold SSE /v1/events/stream open (default: 3.0).",
    )
    return parser.parse_args(argv)


def main(argv: List[str]) -> int:
    args = parse_args(argv)
    base_url = args.base_url.rstrip("/")
    ssl_ctx = build_ssl_context(args.insecure)
    results: List[ProbeResult] = []

    parsed_origin = urllib.parse.urlparse(base_url)
    origin_hdr = {"Origin": f"{parsed_origin.scheme}://{parsed_origin.netloc}"}

    for method, path in PUBLIC_ENDPOINTS:
        results.append(probe_endpoint("public", base_url, method, path, ssl_ctx, args.timeout))

    signup_res, token = register_ephemeral_account(base_url, ssl_ctx, args.timeout)
    results.append(signup_res)

    if token:
        results.append(
            probe_endpoint(
                "authed",
                base_url,
                "PUT",
                "/v1/learning/preferences",
                ssl_ctx,
                args.timeout,
                token=token,
                json_body={
                    "primaryGoal": "exam",
                    "dailyGoalType": "lessons",
                    "dailyGoalTarget": 2,
                    "targetExamDate": "2027-03-15",
                },
                extra_headers=origin_hdr,
            )
        )
        results.append(
            probe_endpoint(
                "authed",
                base_url,
                "POST",
                "/v1/learning/speaking/sessions",
                ssl_ctx,
                args.timeout,
                token=token,
                json_body={"scenarioSlug": "coffee-tea", "locale": "id"},
                extra_headers=origin_hdr,
            )
        )
        for method, path in AUTHED_ENDPOINTS:
            results.append(probe_endpoint("authed", base_url, method, path, ssl_ctx, args.timeout, token=token))
        results.append(probe_sse_stream(base_url, token, ssl_ctx, args.sse_seconds))
    else:
        for method, path in [("PUT", "/v1/learning/preferences")] + AUTHED_ENDPOINTS + [("GET", "/v1/events/stream")]:
            results.append(
                ProbeResult(
                    group="authed",
                    method=method,
                    path=path,
                    status=0,
                    category="FAIL",
                    duration_ms=0,
                    code="signup_failed",
                    request_id="",
                )
            )

    print_table(results, base_url)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
