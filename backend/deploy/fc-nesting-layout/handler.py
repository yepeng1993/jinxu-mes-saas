"""
金序MES 云函数参考实现 —— 几何套料排版（nesting.layout）

部署形态：阿里云函数计算 FC（自定义容器，gunicorn 承载 WSGI handler）。
调用模式：异步「提交 + 轮询」，与后端 CloudAgent 契约一致：

  提交：POST {endpoint}
        请求体 {"payload": {...}, "traceId": "...", "tenantId": 123}
        响应体 {"taskId": "<uuid>"}

  轮询：GET {resultPath}（绝对 URL 模板，末尾含 /{taskId}）
        {"status":"RUNNING"} / {"status":"SUCCESS","payload":{...}} / {"status":"FAIL","payload":{"error":...}}

算法：Shapely 几何 + Bottom-Left 启发式（轮廓外扩割缝/间距，真实几何碰撞校验）。
说明：结果非全局最优，适合报价阶段快速排样；若要接近人工排版需叠加 SA/GA 优化。
任务状态优先存 Redis（多 worker/副本共享），未配置 REDIS_HOST 时回退进程内字典（仅单实例）。
"""

import json
import os
import re
import threading
import uuid

from shapely import STRtree
from shapely.affinity import rotate, translate
from shapely.geometry import Polygon, box
from shapely.ops import unary_union

# ---- 任务存储：Redis（多 worker/副本共享），未配置时回退进程内字典 ----
_TASKS = {}
_LOCK = threading.Lock()
_TTL_SECONDS = int(os.getenv("TASK_TTL_SECONDS", "600"))
_KEY_PREFIX = os.getenv("TASK_KEY_PREFIX", "mes:fc:nesting.layout:task:")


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


# ---- 默认参数（与后端契约一致，单位 mm / kg）----
DEFAULT_SHEET_LENGTH = 2440.0
DEFAULT_SHEET_WIDTH = 1220.0
DEFAULT_THICKNESS = 2.0
DEFAULT_DENSITY = 7.85       # g/cm³，钢件近似值
DEFAULT_KERF = 0.3           # 割缝宽度
DEFAULT_SPACING = 3.0        # 件间距
DEFAULT_MARGIN = 10.0        # 板边留边
DEFAULT_MAX_SHEETS = 50
MIN_REMNANT_AREA = 10000.0   # 余料登记最小面积（mm²）
ROTATIONS = (0, 90, 180, 270)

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


def _flag(d, key, default=False):
    v = d.get(key) if isinstance(d, dict) else None
    if v is None:
        return default
    if isinstance(v, bool):
        return v
    return str(v).strip().lower() in ("1", "true", "yes", "y", "on")


def _round(v, n=2):
    return round(float(v), n)


def _coords(ring):
    return [[_round(x), _round(y)] for x, y in ring.coords]


def _make_polygon(part):
    """把零件描述转为 Shapely 多边形：支持 outer/holes 轮廓，否则按长宽构造矩形。"""
    outer = part.get("outer") or part.get("polygon")
    holes = part.get("holes") or []
    try:
        if outer and len(outer) >= 3:
            poly = Polygon(outer, holes)
        else:
            length = _num(part, "lengthMm")
            width = _num(part, "widthMm")
            if length <= 0 or width <= 0:
                return None
            poly = Polygon([(0, 0), (length, 0), (length, width), (0, width)])
        if not poly.is_valid:
            poly = poly.buffer(0)
        if poly.is_empty or poly.area <= 0:
            return None
        if poly.geom_type != "Polygon":
            # buffer(0) 可能返回 MultiPolygon：取面积最大的主轮廓
            poly = max(poly.geoms, key=lambda g: g.area)
        return poly
    except Exception:  # noqa: BLE001 非法轮廓由调用方记 warning
        return None


def _candidates(placed_bounds, margin):
    """Bottom-Left 候选点：板角 + 已放零件包围盒的右上/左上/右下角。"""
    pts = [(margin, margin)]
    for x0, y0, x1, y1 in placed_bounds:
        pts.append((x1, y0))
        pts.append((x1, y1))
        pts.append((x0, y1))
        pts.append((margin, y1))
        pts.append((x1, margin))
    # 去重后按 y 优先、x 次之（越低越靠左越好）
    return sorted(set((round(x, 4), round(y, 4)) for x, y in pts), key=lambda p: (p[1], p[0]))


class _Sheet:
    def __init__(self, index, length, width, thickness, margin, kerf, spacing):
        self.index = index
        self.length = length
        self.width = width
        self.thickness = thickness
        self.margin = margin
        self.usable = box(margin, margin, length - margin, width - margin)
        self.buffer = kerf / 2.0 + spacing / 2.0
        self.placed = []          # 已放置的「外扩后」几何，用于碰撞校验
        self.bounds = []          # 已放置外扩几何的包围盒
        self.placements = []

    def can_place(self, shape):
        if not self.usable.covers(shape):
            return False
        if not self.placed:
            return True
        tree = STRtree(self.placed)
        for idx in tree.query(shape, predicate="intersects"):
            if shape.intersection(self.placed[int(idx)]).area > 1e-6:
                return False
        return True

    def add(self, buffered_shape, original_shape, part, rotation, tx, ty):
        self.placed.append(buffered_shape)
        self.bounds.append(buffered_shape.bounds)
        outer = _coords(original_shape.exterior)
        holes = [_coords(h) for h in original_shape.interiors]
        self.placements.append({
            "partId": part["id"],
            "name": part.get("name"),
            "seq": part.get("seq"),
            "rotation": rotation,
            "xMm": _round(tx),
            "yMm": _round(ty),
            "areaMm2": _round(original_shape.area),
            "outer": outer,
            "holes": holes,
        })

    def remnants(self):
        free = self.usable.difference(unary_union(self.placed))
        geoms = list(getattr(free, "geoms", [free]))
        polys = [g for g in geoms if g.geom_type == "Polygon" and g.area >= MIN_REMNANT_AREA]
        polys.sort(key=lambda g: g.area, reverse=True)
        return [{
            "areaMm2": _round(g.area),
            "outer": _coords(g.exterior),
        } for g in polys[:5]]

    def result(self):
        used = sum(p["areaMm2"] for p in self.placements)
        return {
            "sheetIndex": self.index,
            "sheetNo": f"S{self.index + 1}",
            "lengthMm": self.length,
            "widthMm": self.width,
            "thicknessMm": self.thickness,
            "usedAreaMm2": _round(used),
            "areaMm2": _round(self.length * self.width),
            "utilization": _round(used / (self.length * self.width), 4) if self.length * self.width > 0 else 0,
            "placements": self.placements,
            "remnant": self.remnants(),
        }


def _svg(sheets, length, width, utilization):
    """生成紧凑 SVG 排样图（默认不返回，options.includeSvg=true 时启用）。"""
    parts = []
    for sheet in sheets:
        parts.append(
            f'<text x="8" y="20" font-size="16">板 {sheet["sheetNo"]} '
            f'利用率 {sheet["utilization"] * 100:.1f}%</text>'
        )
        for i, p in enumerate(sheet["placements"]):
            pts = " ".join(f"{x},{y}" for x, y in p["outer"])
            hue = (i * 47) % 360
            parts.append(
                f'<polygon points="{pts}" fill="hsl({hue},70%,70%)" '
                f'stroke="#333" stroke-width="1"/>'
            )
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{length}" height="{width}" '
        f'viewBox="0 0 {length} {width}" preserveAspectRatio="xMinYMin meet">'
        f'<rect x="0" y="0" width="{length}" height="{width}" fill="#f4f4f4" stroke="#999"/>'
        + "".join(parts) + "</svg>"
    )


def compute_nesting(payload):
    """执行几何套料：返回张数、真实利用率、排版坐标、余料与告警。"""
    payload = payload or {}
    options = payload.get("options") or {}

    kerf = _num(options, "kerfMm", DEFAULT_KERF)
    spacing = _num(options, "spacingMm", DEFAULT_SPACING)
    margin = _num(options, "marginMm", DEFAULT_MARGIN)
    allow_rotation = _flag(options, "allowRotation", True)
    max_sheets = max(1, _int(options, "maxSheetsPerLayout", DEFAULT_MAX_SHEETS))
    include_svg = _flag(options, "includeSvg", False)

    # 板材规格：优先 sheets[0]（多板材混排后续版本支持），否则用顶层字段，最后用默认板规
    sheet_spec = (payload.get("sheets") or [{}])[0] if payload.get("sheets") else {}
    sheet_length = _num(sheet_spec, "lengthMm", _num(payload, "sheetLengthMm", DEFAULT_SHEET_LENGTH))
    sheet_width = _num(sheet_spec, "widthMm", _num(payload, "sheetWidthMm", DEFAULT_SHEET_WIDTH))
    thickness = _num(sheet_spec, "thicknessMm", _num(payload, "thicknessMm", DEFAULT_THICKNESS))
    density = _num(sheet_spec, "density", _num(payload, "density", DEFAULT_DENSITY)) or DEFAULT_DENSITY

    warnings = []
    if payload.get("sheets") and len(payload["sheets"]) > 1:
        warnings.append("当前版本仅支持单一板规，已取 sheets[0]")

    # 零件展开为实例（按面积降序，同面积按 id 稳定排序，保证结果可复现）
    instances = []
    skipped = []
    for part in payload.get("parts") or []:
        poly = _make_polygon(part)
        if poly is None:
            skipped.append(part.get("id") or part.get("name"))
            continue
        qty = max(1, _int(part, "qty", 1))
        part_id = str(part.get("id") or part.get("name") or "P")
        for seq in range(1, qty + 1):
            instances.append({
                "id": part_id,
                "name": part.get("name"),
                "seq": seq,
                "poly": poly,
                "area": poly.area,
                "allowRotate": _flag(part, "allowRotate", allow_rotation),
            })
    if skipped:
        warnings.append("轮廓非法/缺失，已跳过零件：" + ", ".join(str(s) for s in skipped))
    instances.sort(key=lambda p: (-p["area"], p["id"], p["seq"]))

    sheets = []
    unplaced = 0
    for inst in instances:
        angles = ROTATIONS if inst["allowRotate"] else (0,)
        placed = False
        for sheet in sheets:
            if _try_place(sheet, inst, angles):
                placed = True
                break
        if placed:
            continue
        if len(sheets) >= max_sheets:
            unplaced += 1
            continue
        sheet = _Sheet(len(sheets), sheet_length, sheet_width, thickness, margin, kerf, spacing)
        sheets.append(sheet)
        if _try_place(sheet, inst, angles):
            placed = True
        if not placed:
            unplaced += 1
    if unplaced:
        warnings.append(f"超出 {max_sheets} 张板限制，未排入零件实例数：{unplaced}")

    part_area = sum(p["areaMm2"] for s in sheets for p in s.placements)
    sheet_area = sheet_length * sheet_width
    sheet_count = len(sheets)
    utilization = part_area / (sheet_area * sheet_count) if sheet_count > 0 and sheet_area > 0 else 0.0
    sheet_weight = sheet_area * thickness * density / 1_000_000.0

    result = {
        "sheetCount": sheet_count,
        "nestingUtilization": _round(utilization, 4),
        "utilization": _round(utilization, 4),
        "partAreaMm2": _round(part_area),
        "sheetAreaMm2": _round(sheet_area),
        "totalWeightKg": _round(sheet_weight * sheet_count, 4),
        "layouts": [s.result() for s in sheets],
        "algorithm": "bottom-left-shapely",
        "engine": "nesting-fc",
        "warnings": warnings,
    }
    if include_svg and sheets:
        result["svg"] = _svg(result["layouts"], sheet_length, sheet_width, utilization)
    return result


def _try_place(sheet, inst, angles):
    """在单张板上按角度尝试放置，成功返回 True 并落库。"""
    for angle in angles:
        # 先旋转再外扩，并对「外扩轮廓 / 原始轮廓」应用同一平移，保证坐标严格对应
        orig_rot = rotate(inst["poly"], angle, origin=(0, 0), use_radians=False) if angle else inst["poly"]
        buffered_rot = orig_rot.buffer(sheet.buffer, join_style=1)  # 圆角外扩，避免尖角假碰撞
        shift_x, shift_y = -buffered_rot.bounds[0], -buffered_rot.bounds[1]
        buffered = translate(buffered_rot, shift_x, shift_y)
        orig_norm = translate(orig_rot, shift_x, shift_y)
        for x, y in _candidates(sheet.bounds, sheet.margin):
            cand = translate(buffered, x, y)
            if not sheet.can_place(cand):
                continue
            sheet.add(cand, translate(orig_norm, x, y), inst, angle, x, y)
            return True
    return False


def _run_task(task_id, payload):
    try:
        result = compute_nesting(payload)
        _store_update(task_id, {"status": "SUCCESS", "payload": result, "warnings": result["warnings"]})
    except Exception as e:  # noqa: BLE001 云函数需兜底为 FAIL
        _store_update(task_id, {"status": "FAIL", "payload": {"error": str(e)}})


def _read_body(environ):
    """读取请求体：兼容 Content-Length、chunked 与 gunicorn 已解码的情况。"""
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
    """手动解 chunked 编码（wsgiref 不解码，gunicorn 会先解码并置 wsgi.input_terminated）。"""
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

    if path == "/health":
        return _respond(start_response, 200, {"status": "ok", "storage": _STORAGE,
                                              "engine": "bottom-left-shapely"})

    # 提交任务：任何 POST 视为提交（endpoint 指向提交地址）
    if method == "POST":
        raw = _read_body(environ)
        print(f"[fc] nesting submit path={path} body-bytes={len(raw)}", flush=True)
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
