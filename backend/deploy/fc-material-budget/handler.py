"""
金序MES 云函数参考实现 —— 用料预算（material.budget）

部署形态：阿里云函数计算 FC，Python 运行时（原生 WSGI 风格 handler）。
调用模式：异步「提交 + 轮询」。与后端 CloudAgent 适配器的契约严格对齐：

  提交：POST {endpoint}
        请求体 {"payload": {...}, "traceId": "...", "tenantId": 123}
        响应体 {"taskId": "<uuid>"}

  轮询：GET {resultPath}  （resultPath 为绝对 URL 模板，末尾含 /{taskId}）
        进行中 {"status": "RUNNING"}
        完成   {"status": "SUCCESS", "payload": {...}, "warnings": []}
        失败   {"status": "FAIL",    "payload": {"error": "..."}}

注意：任务状态优先存 Redis（多 worker / 多副本可共享轮询结果），未配置 REDIS_HOST 时
     回退进程内字典（仅单实例可用）。
"""

import json
import os
import re
import threading
import uuid

# ---- 任务存储：Redis（多 worker/多副本共享），未配置时回退进程内字典 ----
_TASKS = {}
_LOCK = threading.Lock()
_TTL_SECONDS = int(os.getenv("TASK_TTL_SECONDS", "600"))
_KEY_PREFIX = os.getenv("TASK_KEY_PREFIX", "mes:fc:material.budget:task:")


def _init_redis():
    host = os.getenv("REDIS_HOST")
    if not host:
        return None
    try:
        import redis  # 延迟导入：未配置 Redis 时无需该依赖

        client = redis.Redis(
            host=host,
            port=int(os.getenv("REDIS_PORT", "6379")),
            db=int(os.getenv("REDIS_DB", "0")),
            password=os.getenv("REDIS_PASSWORD") or None,
            decode_responses=True,
            socket_connect_timeout=2,
            socket_timeout=2,
        )
        client.ping()
        print(f"[fc] 任务状态存储：Redis {host}:{os.getenv('REDIS_PORT', '6379')}", flush=True)
        return client
    except Exception as e:  # noqa: BLE001 配置异常时降级，不阻断函数执行
        print(f"[fc] Redis 不可用，回退进程内存储：{e}", flush=True)
        return None


_REDIS = _init_redis()
_STORAGE = "redis" if _REDIS else "memory"


def _task_key(task_id):
    return _KEY_PREFIX + task_id


def _store_put(task_id, task):
    if _REDIS:
        _REDIS.set(_task_key(task_id), json.dumps(task, ensure_ascii=False), ex=_TTL_SECONDS)
        return
    with _LOCK:
        _TASKS[task_id] = task


def _store_get(task_id):
    if _REDIS:
        raw = _REDIS.get(_task_key(task_id))
        return json.loads(raw) if raw else None
    with _LOCK:
        return _TASKS.get(task_id)


def _store_update(task_id, patch):
    task = _store_get(task_id) or {"status": "RUNNING", "payload": None, "warnings": []}
    task.update(patch)
    _store_put(task_id, task)


# ---- 与后端 MaterialBudgetAgent 保持一致的默认参数 ----
DEFAULT_DENSITY = 7.85     # 板材密度 g/cm³（钢件近似）
DEFAULT_YIELD = 0.78       # 套料利用率

_RESULT_RE = re.compile(r"^/result/([^/]+)$")


def _num(d, key, default=0.0):
    v = d.get(key) if isinstance(d, dict) else None
    if v is None:
        return default
    try:
        return float(v)
    except (TypeError, ValueError):
        return default


def _int(d, key, default=0):
    v = d.get(key) if isinstance(d, dict) else None
    if v is None:
        return default
    try:
        return int(v)
    except (TypeError, ValueError):
        return default


def compute_budget(payload):
    """执行用料预算计算，返回结构化结果（与 Java 本地实现口径一致）。"""
    payload = payload or {}
    parts = payload.get("parts") or []

    sheet_l = _num(payload, "sheetLengthMm")
    sheet_w = _num(payload, "sheetWidthMm")
    thickness = _num(payload, "thicknessMm")
    density = _num(payload, "density") or DEFAULT_DENSITY
    # 上游 nesting.layout 的真实排版结果优先：张数与利用率直接消费；否则按经验利用率估算
    layout_sheet_count = _int(payload, "sheetCount")
    layout_utilization = _num(payload, "nestingUtilization")
    from_layout = layout_sheet_count > 0 and layout_utilization > 0
    nesting_yield = layout_utilization if from_layout else (_num(payload, "nestingYield") or DEFAULT_YIELD)

    sheet_area = sheet_l * sheet_w
    sheet_weight = sheet_area * thickness * density / 1_000_000.0

    part_area = 0.0
    for p in parts:
        area = _num(p, "areaMm2")
        if area <= 0:
            area = _num(p, "lengthMm") * _num(p, "widthMm")
        part_area += area * max(1, _int(p, "qty"))

    if from_layout:
        sheet_count = layout_sheet_count
    else:
        need_area = part_area / nesting_yield if nesting_yield > 0 else 0.0
        # 向上取整张数
        sheet_count = int(-(-need_area // sheet_area)) if sheet_area > 0 else 0

    sheet_weight_kg = round(sheet_weight, 4)
    return {
        "items": [
            {
                "materialType": "板材",
                "thicknessMm": thickness,
                "sheetLengthMm": sheet_l,
                "sheetWidthMm": sheet_w,
                "sheetWeightKg": sheet_weight_kg,
                "sheetCount": sheet_count,
                "partAreaMm2": round(part_area, 2),
                "nestingYield": round(nesting_yield * 100.0, 2),
            }
        ],
        "sheetCount": sheet_count,
        "totalWeightKg": round(sheet_weight * sheet_count, 4),
        "partAreaMm2": round(part_area, 2),
        "nestingYield": round(nesting_yield, 2),
        "calculation": "layout" if from_layout else "estimate",
        "engine": "cloud-fc",
    }


def _run_task(task_id, payload):
    try:
        result = compute_budget(payload)
        _store_update(task_id, {"status": "SUCCESS", "payload": result})
    except Exception as e:  # noqa: BLE001 云函数需兜底为 FAIL
        _store_update(task_id, {"status": "FAIL", "payload": {"error": str(e)}})


def _read_body(environ):
    """读取请求体：兼容 Content-Length 与 chunked 传输。

    gunicorn 会先解码 chunked 并置 wsgi.input_terminated=True（此时请求体已是纯 JSON），
    若仍按 chunked 解析会把 JSON 首字符当十六进制长度，导致 500。
    """
    if environ.get("wsgi.input_terminated"):
        return environ["wsgi.input"].read()
    te = (environ.get("HTTP_TRANSFER_ENCODING") or environ.get("TRANSFER_ENCODING") or "").lower()
    if "chunked" in te:
        return _read_chunked(environ["wsgi.input"])
    try:
        length = int(environ.get("CONTENT_LENGTH") or 0)
    except (TypeError, ValueError):
        length = 0
    if length <= 0:
        return b""
    return environ["wsgi.input"].read(length)


def _read_chunked(stream):
    """手动解 chunked 编码（wsgiref 不解码，FC/gunicorn 通常已解码并给出 CONTENT_LENGTH）。"""
    data = bytearray()
    while True:
        line = stream.readline().strip()
        if not line:
            break
        size = int(line.split(b";")[0], 16)
        if size == 0:
            stream.readline()  # 丢弃尾部空行
            break
        data.extend(stream.read(size))
        stream.readline()  # 丢弃 chunk 尾部 CRLF
    return bytes(data)


_STATUS_TEXT = {200: "200 OK", 404: "404 Not Found", 500: "500 Internal Server Error"}


def _respond(start_response, code, obj):
    body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
    start_response(
        _STATUS_TEXT.get(code, f"{code} OK"),
        [
            ("Content-Type", "application/json; charset=utf-8"),
            ("Content-Length", str(len(body))),
        ],
    )
    return [body]


def handler(environ, start_response):
    """FC HTTP 触发器入口（WSGI 风格）。"""
    method = environ.get("REQUEST_METHOD", "GET").upper()
    path = environ.get("PATH_INFO", "/") or "/"

    # 健康检查
    if path == "/health":
        return _respond(start_response, 200, {"status": "ok", "storage": _STORAGE})

    # 提交任务：任何 POST 视为提交（endpoint 指向提交地址）
    if method == "POST":
        raw = _read_body(environ)
        print(f"[fc] submit path={path} content-length={environ.get('CONTENT_LENGTH')} "
              f"transfer-encoding={environ.get('HTTP_TRANSFER_ENCODING')} body-bytes={len(raw)}", flush=True)
        try:
            data = json.loads(raw.decode("utf-8") or "{}")
        except (ValueError, UnicodeDecodeError):
            data = {}
        task_id = str(uuid.uuid4())
        _store_put(task_id, {"status": "RUNNING", "payload": None, "warnings": []})
        threading.Thread(target=_run_task, args=(task_id, data.get("payload") or {}), daemon=True).start()
        return _respond(start_response, 200, {"taskId": task_id})

    # 查询结果：GET /result/{taskId}
    m = _RESULT_RE.match(path)
    if method == "GET" and m:
        task_id = m.group(1)
        task = _store_get(task_id)
        if task is None:
            return _respond(start_response, 404, {"status": "FAIL", "payload": {"error": "task not found"}})
        return _respond(start_response, 200, task)

    return _respond(start_response, 404, {"status": "FAIL", "payload": {"error": "not found"}})
