<template>
  <div class="drawing-cost">
    <!-- ① 图纸上传 -->
    <el-card shadow="never" class="mb16">
      <template #header>
        <div class="card-header">
          <span>① 上传客户图纸</span>
          <el-button v-if="drawing" size="small" text type="danger" @click="clearDrawing">移除</el-button>
        </div>
      </template>

      <el-upload
        v-if="!drawing"
        drag
        :auto-upload="false"
        :show-file-list="false"
        accept=".png,.jpg,.jpeg,.webp,.svg,.pdf,.dxf,.dwg"
        :on-change="onFileChange"
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="upload-text">将图纸拖到此处，或<em>点击选择</em></div>
        <div class="upload-hint">支持 DXF / DWG / PDF / 图片（PNG、JPG、SVG），单个文件不超过 20MB</div>
      </el-upload>

      <div v-else class="drawing-preview">
        <div class="preview-box" :class="{ 'preview-box-dxf': drawing.isDxf }">
          <img v-if="drawing.isImage" :src="drawing.previewUrl" :alt="drawing.name" class="preview-img" />
          <iframe v-else-if="drawing.isPdf" :src="drawing.previewUrl" class="preview-pdf" title="图纸预览" />
          <div v-else-if="drawing.isDxf" class="dxf-canvas-box">
            <div class="dxf-toolbar">
              <el-switch v-model="showDims" size="small" active-text="尺寸标注" @change="render" />
              <el-button size="small" :icon="ZoomOut" :disabled="!dxfInfo" @click="zoomBy(-0.2)" />
              <span class="zoom-text">{{ Math.round(zoom * 100) }}%</span>
              <el-button size="small" :icon="ZoomIn" :disabled="!dxfInfo" @click="zoomBy(0.2)" />
              <el-button size="small" :icon="Refresh" :disabled="!dxfInfo" @click="fitView">适应窗口</el-button>
            </div>
            <canvas
              ref="previewCanvas"
              :width="canvasW"
              :height="canvasH"
              class="preview-canvas"
              @wheel.prevent="onWheel"
            />
          </div>
          <div v-else class="preview-placeholder">
            <el-icon :size="42"><Document /></el-icon>
            <p>{{ drawing.ext }} 专业图纸</p>
            <span>DWG 为二进制格式，请导出为 DXF 后再上传</span>
          </div>
        </div>
        <div class="file-meta">
          <span class="file-name">{{ drawing.name }}</span>
          <el-tag size="small" type="info">{{ drawing.ext }}</el-tag>
          <span class="file-size">{{ formatSize(drawing.size) }}</span>
        </div>
        <div v-if="dxfInfo" class="dxf-meta">
          <el-tag size="small" type="success">已解析</el-tag>
          <span>轮廓 {{ dxfInfo.widthMm }} × {{ dxfInfo.heightMm }} mm</span>
          <span>孔 {{ dxfInfo.circleCount }} 个</span>
          <span v-if="dxfInfo.thicknessMm">板厚 t={{ dxfInfo.thicknessMm }}</span>
          <span v-if="dxfInfo.partNo">图号 {{ dxfInfo.partNo }}</span>
        </div>
        <div v-if="layers.length" class="layer-legend">
          <span class="legend-title">图层：</span>
          <span v-for="layer in layers" :key="layer.name" class="legend-item">
            <i class="dot" :style="{ background: layer.color }" />
            {{ layer.name }}
          </span>
        </div>
      </div>

      <el-alert
        v-if="dxfInfo"
        class="mt12"
        type="success"
        :closable="false"
        show-icon
        :title="`已从 DXF 提取轮廓尺寸 ${dxfInfo.widthMm} × ${dxfInfo.heightMm} mm 并回填零件清单，请核对后测算。`"
      />
      <el-alert
        v-else
        class="mt12"
        type="info"
        :closable="false"
        show-icon
        title="DXF 会在线解析轮廓并自动回填尺寸；DWG 请另存为 DXF；PDF / 图片仅预览，尺寸需手工确认。"
      />
    </el-card>

    <!-- ② 零件清单 -->
    <el-card shadow="never" class="mb16">
      <template #header>
        <div class="card-header">
          <span>② 零件清单</span>
          <div>
            <el-button size="small" :icon="Plus" @click="addPart">添加零件</el-button>
            <el-button size="small" :icon="DocumentCopy" @click="fillSampleParts">载入示例</el-button>
          </div>
        </div>
      </template>

      <el-table :data="parts" border size="small" class="parts-table">
        <el-table-column label="序号" type="index" width="60" align="center" />
        <el-table-column label="图号" min-width="120">
          <template #default="{ row }">
            <el-input v-model="row.partNo" size="small" placeholder="如 P-01" />
          </template>
        </el-table-column>
        <el-table-column label="零件名称" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.partName" size="small" placeholder="如 侧板" />
          </template>
        </el-table-column>
        <el-table-column label="数量" width="100">
          <template #default="{ row }">
            <el-input-number v-model="row.qty" size="small" :min="1" :step="1" controls-position="right" />
          </template>
        </el-table-column>
        <el-table-column label="材质" width="110">
          <template #default="{ row }">
            <el-input v-model="row.material" size="small" placeholder="SPCC" />
          </template>
        </el-table-column>
        <el-table-column label="板厚(mm)" width="120">
          <template #default="{ row }">
            <el-input-number
              v-model="row.thicknessMm"
              size="small"
              :min="0"
              :precision="2"
              :step="0.1"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="长(mm)" width="120">
          <template #default="{ row }">
            <el-input-number
              v-model="row.lengthMm"
              size="small"
              :min="0"
              :precision="1"
              :step="10"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="宽(mm)" width="120">
          <template #default="{ row }">
            <el-input-number
              v-model="row.widthMm"
              size="small"
              :min="0"
              :precision="1"
              :step="10"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70" align="center">
          <template #default="{ $index }">
            <el-button size="small" text type="danger" :disabled="parts.length <= 1" @click="removePart($index)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- ③ 板材与成本参数 -->
    <el-card shadow="never" class="mb16">
      <template #header>
        <div class="card-header"><span>③ 板材与成本参数</span></div>
      </template>
      <el-form label-width="128px" label-position="left">
        <el-row :gutter="20">
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="板材长(mm)">
              <el-input-number v-model="params.sheetLengthMm" :min="0" :step="10" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="板材宽(mm)">
              <el-input-number v-model="params.sheetWidthMm" :min="0" :step="10" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="板材厚度(mm)">
              <el-input-number v-model="params.thicknessMm" :min="0" :precision="2" :step="0.1" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="套料利用率(%)">
              <el-input-number v-model="params.nestingYield" :min="1" :max="100" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="密度(g/cm³)">
              <el-input-number v-model="params.density" :min="0" :precision="2" :step="0.05" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="板材单价(元/kg)">
              <el-input-number v-model="params.materialPricePerKg" :min="0" :precision="2" :step="0.1" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="单件工时(h)">
              <el-input-number v-model="params.laborHours" :min="0" :precision="2" :step="0.1" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="工时单价(元/h)">
              <el-input-number v-model="params.laborRatePerHour" :min="0" :precision="2" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="单件机时(h)">
              <el-input-number v-model="params.machineHours" :min="0" :precision="2" :step="0.1" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="机时单价(元/h)">
              <el-input-number v-model="params.machineRatePerHour" :min="0" :precision="2" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="能耗辅料比例(%)">
              <el-input-number v-model="params.energyPercent" :min="0" :max="100" controls-position="right" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12" :lg="8">
            <el-form-item label="整单数量(件)">
              <el-input-number v-model="params.qty" :min="1" :step="1" controls-position="right" />
            </el-form-item>
          </el-col>
        </el-row>

        <div class="actions">
          <el-button type="primary" :icon="VideoPlay" :loading="running" @click="estimate">测算成本</el-button>
          <el-button :icon="Refresh" :disabled="running" @click="resetAll">重置</el-button>
          <span class="actions-tip">估算级结果，供报价参考，不作为精确会计凭证</span>
        </div>
      </el-form>
    </el-card>

    <!-- ④ 测算结果 -->
    <el-card v-if="result" shadow="never">
      <template #header>
        <div class="card-header">
          <span>④ 成本测算结果</span>
          <el-tag size="small" :type="runResult.success ? 'success' : 'danger'">
            {{ runResult.success ? '执行成功' : '执行失败' }}
          </el-tag>
        </div>
      </template>

      <el-row :gutter="14" class="kpi-row">
        <el-col :xs="12" :sm="6">
          <div class="kpi">
            <div class="kpi-label">板材张数</div>
            <div class="kpi-value">{{ fmtNum(result.sheetCount, 0) }}<small>张</small></div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="6">
          <div class="kpi">
            <div class="kpi-label">材料总重</div>
            <div class="kpi-value">{{ fmtNum(result.totalWeightKg, 2) }}<small>kg</small></div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="6">
          <div class="kpi">
            <div class="kpi-label">整单成本</div>
            <div class="kpi-value">{{ fmtMoney(result.totalCost) }}<small>元</small></div>
          </div>
        </el-col>
        <el-col :xs="12" :sm="6">
          <div class="kpi kpi-primary">
            <div class="kpi-label">单件成本</div>
            <div class="kpi-value">{{ fmtMoney(result.unitCost) }}<small>元/件</small></div>
          </div>
        </el-col>
      </el-row>

      <el-table :data="costRows" border size="small" class="mt16">
        <el-table-column prop="label" label="成本项" width="140" />
        <el-table-column label="金额(元)" width="140" align="right">
          <template #default="{ row }">{{ fmtMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="占比">
          <template #default="{ row }">
            <el-progress :percentage="row.percent" :stroke-width="10" :format="p => p + '%'" />
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, DocumentCopy, Plus, Refresh, UploadFilled, VideoPlay, ZoomIn, ZoomOut } from '@element-plus/icons-vue'
import DxfParser from 'dxf-parser'
import { agentApi } from '@/api'

/** 允许上传的图纸格式 */
const ALLOWED_EXT = ['PNG', 'JPG', 'JPEG', 'WEBP', 'SVG', 'PDF', 'DXF', 'DWG']
/** 图纸大小上限（20MB） */
const MAX_SIZE = 20 * 1024 * 1024

// ---------- 图纸 ----------
const drawing = ref(null)
/** DXF 预览画布（固定内部分辨率，CSS 自适应宽度） */
const canvasW = 1000
const canvasH = 340
const previewCanvas = ref(null)
/** DXF 解析结果：轮廓尺寸、孔数、标题栏信息 */
const dxfInfo = ref(null)
/** 已解析几何，供缩放重绘复用 */
const parsedGeometry = ref(null)
const layers = ref([])
const zoom = ref(1)
/** 是否显示尺寸标注（总长/总宽 + 孔位引线） */
const showDims = ref(true)
/** 图层默认色板（按出现顺序取色） */
const LAYER_COLORS = ['#303133', '#d93026', '#409eff', '#67c23a', '#e6a23c', '#909399']

function onFileChange(uploadFile) {
  const file = uploadFile?.raw
  if (!file) return
  const ext = (file.name.split('.').pop() || '').toUpperCase()
  if (!ALLOWED_EXT.includes(ext)) {
    ElMessage.error('仅支持图片 / PDF / DXF / DWG 格式')
    return
  }
  if (file.size > MAX_SIZE) {
    ElMessage.warning('图纸文件请控制在 20MB 以内')
    return
  }
  revokePreview()
  dxfInfo.value = null
  const isImage = ['PNG', 'JPG', 'JPEG', 'WEBP', 'SVG'].includes(ext)
  const isPdf = ext === 'PDF'
  const isDxf = ext === 'DXF'
  drawing.value = {
    name: file.name,
    ext,
    size: file.size,
    isImage,
    isPdf,
    isDxf,
    previewUrl: isImage || isPdf ? URL.createObjectURL(file) : ''
  }
  if (isDxf) {
    parseDxfFile(file)
  }
}

/**
 * 解析 DXF：在画布预览轮廓，并把包围盒尺寸回填到零件清单。
 * 仅依赖浏览器端 dxf-parser，无需后端解析服务。
 */
async function parseDxfFile(file) {
  try {
    const text = await file.text()
    const parsed = new DxfParser().parseSync(text)
    await nextTick()
    const geometry = collectGeometry(parsed)
    parsedGeometry.value = geometry
    layers.value = [...new Set([...geometry.lines, ...geometry.circles].map(g => g.layer))].map(
      (name, i) => ({ name, color: LAYER_COLORS[i % LAYER_COLORS.length] })
    )
    zoom.value = 1
    const bbox = render()
    const meta = extractMeta(geometry.texts, file.name)
    dxfInfo.value = { ...bbox, ...meta }
    applyPartFromDxf(bbox, meta)
    if (meta.thicknessMm) {
      params.thicknessMm = meta.thicknessMm
    }
    ElMessage.success(`已解析 DXF：轮廓 ${bbox.widthMm} × ${bbox.heightMm} mm`)
  } catch (e) {
    parsedGeometry.value = null
    layers.value = []
    dxfInfo.value = null
    ElMessage.error('该 DXF 无法解析，请另存为 ASCII DXF（R12 / 2000）后重试')
  }
}

/** 收集可绘制的几何（线段、圆、圆弧、文字），并统一到 mm 坐标 */
function collectGeometry(parsed) {
  const lines = []
  const circles = []
  const texts = []
  for (const e of parsed?.entities || []) {
    const layer = e.layer || '0'
    if (e.type === 'LINE' || e.type === 'LWPOLYLINE' || e.type === 'POLYLINE') {
      // dxf-parser 统一把 LINE / 多段线规整为 vertices 数组
      const pts = (e.vertices || []).map(v => [v.x, v.y])
      if (pts.length > 1) {
        lines.push({ layer, points: pts, closed: !!e.shape || !!e.closed })
      }
    } else if (e.type === 'CIRCLE') {
      circles.push({ layer, cx: e.center.x, cy: e.center.y, r: e.radius })
    } else if (e.type === 'ARC') {
      const pts = arcPoints(e)
      if (pts.length > 1) lines.push({ layer, points: pts })
    } else if (e.type === 'TEXT' || e.type === 'MTEXT') {
      if (e.text) {
        const p = e.startPoint || e.position || {}
        texts.push({ x: p.x, y: p.y, text: String(e.text), height: e.textHeight || 2.5 })
      }
    }
  }
  return { lines, circles, texts }
}

/** 圆弧采样：dxf-parser 输出弧度，兼容个别以角度给出的文件 */
function arcPoints(arc) {
  let start = arc.startAngle ?? 0
  let end = arc.endAngle ?? Math.PI * 2
  if (Math.abs(start) > Math.PI * 2 + 0.1 || Math.abs(end) > Math.PI * 2 + 0.1) {
    start = (start * Math.PI) / 180
    end = (end * Math.PI) / 180
  }
  if (end <= start) end += Math.PI * 2
  const steps = 32
  const points = []
  for (let i = 0; i <= steps; i++) {
    const a = start + ((end - start) * i) / steps
    points.push([arc.center.x + arc.radius * Math.cos(a), arc.center.y + arc.radius * Math.sin(a)])
  }
  return points
}

/** 重绘预览（支持缩放），返回外轮廓包围盒（mm） */
function render() {
  const canvas = previewCanvas.value
  const geometry = parsedGeometry.value
  if (!canvas || !geometry) return { widthMm: 0, heightMm: 0, circleCount: 0 }
  const ctx = canvas.getContext('2d')
  ctx.clearRect(0, 0, canvasW, canvasH)
  ctx.fillStyle = '#fff'
  ctx.fillRect(0, 0, canvasW, canvasH)

  const { lines, circles, texts } = geometry
  let minX = Infinity
  let minY = Infinity
  let maxX = -Infinity
  let maxY = -Infinity
  const track = (x, y) => {
    minX = Math.min(minX, x)
    minY = Math.min(minY, y)
    maxX = Math.max(maxX, x)
    maxY = Math.max(maxY, y)
  }
  lines.forEach(l => l.points.forEach(([x, y]) => track(x, y)))
  circles.forEach(c => {
    track(c.cx - c.r, c.cy - c.r)
    track(c.cx + c.r, c.cy + c.r)
  })
  if (!Number.isFinite(minX)) {
    return { widthMm: 0, heightMm: 0, circleCount: circles.length }
  }

  const spanX = Math.max(maxX - minX, 1)
  const spanY = Math.max(maxY - minY, 1)
  // 为外侧尺寸标注预留空间（左、下留白更多）
  const padLeft = 76
  const padRight = 40
  const padTop = 36
  const padBottom = 70
  const fit = Math.min(
    (canvasW - padLeft - padRight) / spanX,
    (canvasH - padTop - padBottom) / spanY
  )
  const scale = fit * zoom.value
  const offsetX = padLeft + (canvasW - padLeft - padRight - spanX * scale) / 2
  const offsetY = padTop + (canvasH - padTop - padBottom - spanY * scale) / 2
  const tx = x => offsetX + (x - minX) * scale
  // DXF 的 Y 轴向上，画布向下，需翻转
  const ty = y => canvasH - offsetY - (y - minY) * scale
  const colorOf = layer => layers.value.find(l => l.name === layer)?.color || '#303133'

  ctx.lineWidth = 1.4
  lines.forEach(l => {
    ctx.strokeStyle = colorOf(l.layer)
    ctx.beginPath()
    l.points.forEach(([x, y], i) => {
      if (i === 0) ctx.moveTo(tx(x), ty(y))
      else ctx.lineTo(tx(x), ty(y))
    })
    if (l.closed && l.points.length > 2) {
      const [x0, y0] = l.points[0]
      ctx.lineTo(tx(x0), ty(y0))
    }
    ctx.stroke()
  })
  circles.forEach(c => {
    ctx.strokeStyle = colorOf(c.layer)
    ctx.beginPath()
    ctx.arc(tx(c.cx), ty(c.cy), c.r * scale, 0, Math.PI * 2)
    ctx.stroke()
  })

  // 标题栏与标注文字：只画轮廓范围内的，避免与外侧尺寸线重叠
  ctx.fillStyle = '#606266'
  texts.forEach(t => {
    if (!Number.isFinite(t.x) || !Number.isFinite(t.y)) return
    if (t.x < minX - 1 || t.x > maxX + 1 || t.y < minY - 1 || t.y > maxY + 1) return
    const px = t.height * scale
    if (px < 6) return
    ctx.font = `${Math.min(px, 48)}px "Helvetica Neue", Arial, sans-serif`
    ctx.fillText(t.text, tx(t.x), ty(t.y))
  })

  if (showDims.value) {
    drawDimensions(ctx, { tx, ty, minX, minY, maxX, maxY, spanX, spanY })
    drawHoleCallouts(ctx, tx, ty, circles)
  }

  return {
    widthMm: Math.round(spanX * 10) / 10,
    heightMm: Math.round(spanY * 10) / 10,
    circleCount: circles.length
  }
}

/** 尺寸数值显示：整数不带小数，否则保留 1 位 */
function fmtDim(v) {
  return v % 1 === 0 ? String(v) : v.toFixed(1)
}

/** 尺寸线端部的 45° 斜线标记 */
function drawTick(ctx, x, y) {
  const s = 5
  ctx.beginPath()
  ctx.moveTo(x - s, y + s)
  ctx.lineTo(x + s, y - s)
  ctx.stroke()
}

/** 绘制总长 / 总宽尺寸标注（工程图样式，蓝色尺寸线） */
function drawDimensions(ctx, g) {
  const { tx, ty, minX, minY, maxX, maxY } = g
  const left = tx(minX)
  const right = tx(maxX)
  const top = ty(maxY)
  const bottom = ty(minY)
  const yDim = Math.min(bottom + 40, canvasH - 12)
  const xDim = Math.max(left - 48, 14)

  ctx.save()
  ctx.strokeStyle = '#2b7cd3'
  ctx.fillStyle = '#2b7cd3'
  ctx.lineWidth = 1

  // 水平总长：引出线 + 尺寸线 + 斜标记 + 数值
  ctx.beginPath()
  ctx.moveTo(left, bottom + 4)
  ctx.lineTo(left, yDim + 6)
  ctx.moveTo(right, bottom + 4)
  ctx.lineTo(right, yDim + 6)
  ctx.moveTo(left, yDim)
  ctx.lineTo(right, yDim)
  ctx.stroke()
  drawTick(ctx, left, yDim)
  drawTick(ctx, right, yDim)
  ctx.font = '600 13px "Helvetica Neue", Arial, sans-serif'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'bottom'
  ctx.fillText(fmtDim(g.spanX), (left + right) / 2, yDim - 6)

  // 垂直总宽：尺寸线在左侧，数值竖排
  ctx.beginPath()
  ctx.moveTo(left - 4, bottom)
  ctx.lineTo(xDim - 6, bottom)
  ctx.moveTo(left - 4, top)
  ctx.lineTo(xDim - 6, top)
  ctx.moveTo(xDim, bottom)
  ctx.lineTo(xDim, top)
  ctx.stroke()
  drawTick(ctx, xDim, bottom)
  drawTick(ctx, xDim, top)
  ctx.save()
  ctx.translate(xDim - 10, (top + bottom) / 2)
  ctx.rotate(-Math.PI / 2)
  ctx.textAlign = 'center'
  ctx.textBaseline = 'bottom'
  ctx.fillText(fmtDim(g.spanY), 0, 0)
  ctx.restore()
  ctx.restore()
}

/** 孔位引线标注：按直径合并，如「2 × Ø16」 */
function drawHoleCallouts(ctx, tx, ty, circles) {
  if (!circles.length) return
  const groups = new Map()
  for (const c of circles) {
    const d = Math.round(c.r * 20) / 10
    if (!groups.has(d)) groups.set(d, { d, items: [] })
    groups.get(d).items.push(c)
  }

  ctx.save()
  ctx.strokeStyle = '#909399'
  ctx.fillStyle = '#606266'
  ctx.lineWidth = 1
  ctx.font = '12px "Helvetica Neue", Arial, sans-serif'
  ctx.textBaseline = 'middle'

  let i = 0
  for (const { d, items } of groups.values()) {
    // 取该组最靠右的孔作为引线起点，避免与其它标注重叠
    const pick = items.reduce((a, b) => (b.cx > a.cx ? b : a))
    const sx = tx(pick.cx + pick.r)
    const sy = ty(pick.cy)
    const label = `${items.length} × Ø${fmtDim(d)}`
    const textW = ctx.measureText(label).width
    const dir = sx + 50 + textW > canvasW - 10 ? -1 : 1
    const ex = sx + dir * 28
    const ey = sy + (i % 2 === 0 ? -16 : 16)

    ctx.beginPath()
    ctx.moveTo(sx, sy)
    ctx.lineTo(ex, ey)
    ctx.lineTo(ex + dir * 10, ey)
    ctx.stroke()

    ctx.textAlign = dir === 1 ? 'left' : 'right'
    ctx.fillText(label, ex + dir * 14, ey)
    i++
  }
  ctx.restore()
}

function fitView() {
  zoom.value = 1
  render()
}

function zoomBy(delta) {
  zoom.value = Math.min(4, Math.max(0.4, zoom.value + delta))
  render()
}

function onWheel(event) {
  if (!dxfInfo.value) return
  zoomBy(event.deltaY > 0 ? -0.1 : 0.1)
}

/** 从标题栏文字与文件名提取图号 / 板厚 / 材质 */
function extractMeta(texts, fileName) {
  const joined = (texts || []).map(t => (t && t.text) || t).join(' | ')
  const stem = fileName.replace(/\.(dxf)$/i, '')
  const partNo = (joined.match(/P-\d+/i) || stem.match(/P-\d+/i) || [''])[0]
  const thicknessMm = Number((joined.match(/t\s*=\s*([0-9.]+)/i) || [])[1]) || 0
  const material = (joined.match(/(SPCC|SECC|SUS[0-9]*|AL[0-9]*|Q235)/i) || [])[1] || 'SPCC'
  return { partNo, thicknessMm, material, partName: stem }
}

/** 把解析出的尺寸回填到零件清单：首行空白则填充，否则追加一行 */
function applyPartFromDxf(bbox, meta) {
  const row = {
    partNo: meta.partNo,
    partName: meta.partName,
    qty: 1,
    material: meta.material,
    thicknessMm: meta.thicknessMm || params.thicknessMm,
    lengthMm: bbox.widthMm,
    widthMm: bbox.heightMm
  }
  const first = parts.value[0]
  if (parts.value.length === 1 && !first.lengthMm && !first.widthMm && !first.partNo) {
    parts.value.splice(0, 1, row)
  } else {
    parts.value.push(row)
  }
}

function revokePreview() {
  if (drawing.value?.previewUrl) {
    URL.revokeObjectURL(drawing.value.previewUrl)
  }
}

function clearDrawing() {
  revokePreview()
  drawing.value = null
  parsedGeometry.value = null
  layers.value = []
  dxfInfo.value = null
  zoom.value = 1
}

onBeforeUnmount(revokePreview)

// ---------- 零件清单 ----------
const parts = ref([emptyPart()])

function emptyPart() {
  return { partNo: '', partName: '', qty: 1, material: 'SPCC', thicknessMm: 1.5, lengthMm: 0, widthMm: 0 }
}

function addPart() {
  parts.value.push(emptyPart())
}

function removePart(index) {
  parts.value.splice(index, 1)
}

function fillSampleParts() {
  parts.value = [
    { partNo: 'P-01', partName: '侧板', qty: 2, material: 'SPCC', thicknessMm: 1.5, lengthMm: 300, widthMm: 200 },
    { partNo: 'P-02', partName: '底板', qty: 1, material: 'SPCC', thicknessMm: 1.5, lengthMm: 400, widthMm: 300 }
  ]
}

// ---------- 参数 ----------
const params = reactive({
  sheetLengthMm: 1000,
  sheetWidthMm: 1000,
  thicknessMm: 1.5,
  nestingYield: 78,
  density: 7.85,
  materialPricePerKg: 5.5,
  laborHours: 0.6,
  laborRatePerHour: 60,
  machineHours: 0.3,
  machineRatePerHour: 80,
  energyPercent: 15,
  qty: 100
})

// ---------- 执行 ----------
const running = ref(false)
const runResult = ref(null)
const result = computed(() => runResult.value?.finalPayload || null)

async function estimate() {
  // 防重：测算期间忽略重复点击
  if (running.value) return
  const invalid = parts.value.find(p => !p.qty || p.qty <= 0 || p.lengthMm <= 0 || p.widthMm <= 0)
  if (invalid) {
    ElMessage.warning('请补全零件清单：数量、长、宽需大于 0')
    return
  }
  if (params.sheetLengthMm <= 0 || params.sheetWidthMm <= 0 || params.thicknessMm <= 0) {
    ElMessage.warning('请填写有效的板材尺寸与厚度')
    return
  }
  running.value = true
  runResult.value = null
  try {
    const payload = {
      // 图纸元信息：解析服务接入后作为解析任务标识
      drawingName: drawing.value?.name || '手工录入图纸',
      fileFormat: drawing.value?.ext || 'MANUAL',
      parts: parts.value.map(p => ({
        partNo: p.partNo,
        name: p.partName || p.partNo,
        qty: p.qty,
        material: p.material,
        lengthMm: p.lengthMm,
        widthMm: p.widthMm,
        thicknessMm: p.thicknessMm
      })),
      sheetLengthMm: params.sheetLengthMm,
      sheetWidthMm: params.sheetWidthMm,
      thicknessMm: params.thicknessMm,
      density: params.density,
      nestingYield: params.nestingYield / 100,
      materialPricePerKg: params.materialPricePerKg,
      laborHours: params.laborHours,
      laborRatePerHour: params.laborRatePerHour,
      machineHours: params.machineHours,
      machineRatePerHour: params.machineRatePerHour,
      energyRatio: params.energyPercent / 100,
      qty: params.qty
    }
    runResult.value = await agentApi.pipeline({ pipelineName: 'drawing-to-cost', payload })
    if (runResult.value?.success) {
      ElMessage.success('成本测算完成')
    } else {
      ElMessage.error('测算未完成，请查看流水线明细')
    }
  } finally {
    running.value = false
  }
}

function resetAll() {
  clearDrawing()
  parts.value = [emptyPart()]
  Object.assign(params, {
    sheetLengthMm: 1000,
    sheetWidthMm: 1000,
    thicknessMm: 1.5,
    nestingYield: 78,
    density: 7.85,
    materialPricePerKg: 5.5,
    laborHours: 0.6,
    laborRatePerHour: 60,
    machineHours: 0.3,
    machineRatePerHour: 80,
    energyPercent: 15,
    qty: 100
  })
  runResult.value = null
}

// ---------- 展示 ----------
const costRows = computed(() => {
  const r = result.value
  if (!r) return []
  const total = Number(r.totalCost) || 0
  const rows = [
    { label: '材料成本', amount: r.materialCost },
    { label: '人工成本', amount: r.laborCost },
    { label: '设备成本', amount: r.machineCost },
    { label: '能耗辅料', amount: r.energyCost }
  ]
  return rows.map(row => ({
    ...row,
    percent: total > 0 ? Math.round((Number(row.amount) / total) * 100) : 0
  }))
})

function fmtNum(value, digits = 2) {
  const num = Number(value)
  return Number.isFinite(num) ? num.toFixed(digits) : '-'
}

function fmtMoney(value) {
  const num = Number(value)
  return Number.isFinite(num) ? num.toFixed(2) : '-'
}

function formatSize(size) {
  if (!size) return '-'
  return size > 1024 * 1024 ? (size / 1024 / 1024).toFixed(1) + ' MB' : (size / 1024).toFixed(0) + ' KB'
}

</script>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.upload-icon {
  font-size: 36px;
  color: #909399;
  margin-top: 16px;
}

.upload-text {
  color: #606266;
  font-size: 14px;
}

.upload-text em {
  color: var(--el-color-primary);
  font-style: normal;
}

.upload-hint {
  color: #a8abb2;
  font-size: 12px;
  margin-top: 6px;
}

.drawing-preview {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-box {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 220px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  background: #fafafa;
  padding: 8px;
}

.preview-img {
  max-width: 100%;
  max-height: 300px;
  object-fit: contain;
}

.preview-canvas {
  display: block;
  width: 100%;
  height: auto;
  background: #fff;
  border-radius: 4px;
}

.preview-box-dxf {
  padding: 0;
  background: #fff;
}

.dxf-canvas-box {
  width: 100%;
}

.dxf-toolbar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding: 6px 10px;
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.zoom-text {
  min-width: 46px;
  text-align: center;
  font-size: 12px;
  color: #606266;
}

.layer-legend {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  color: #606266;
}

.legend-title {
  color: #909399;
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}

.dxf-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #606266;
}

.preview-pdf {
  width: 100%;
  height: 300px;
  border: 0;
}

.preview-placeholder {
  text-align: center;
  color: #909399;
}

.preview-placeholder p {
  margin: 6px 0 2px;
  color: #606266;
  font-weight: 600;
}

.preview-placeholder span {
  font-size: 12px;
}

.file-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}

.file-name {
  color: #303133;
  word-break: break-all;
}

.file-size {
  color: #909399;
}

.parts-table :deep(.el-input-number) {
  width: 100%;
}

.actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
}

.actions-tip {
  color: #a8abb2;
  font-size: 12px;
}

.kpi-row {
  margin-top: 4px;
}

.kpi {
  border-radius: 8px;
  padding: 14px 16px;
  background: #f5f7fa;
}

.kpi-primary {
  background: linear-gradient(135deg, #ecf5ff, #e6f0ff);
}

.kpi-label {
  color: #909399;
  font-size: 12px;
}

.kpi-value {
  margin-top: 6px;
  font-size: 24px;
  font-weight: 600;
  color: #303133;
  line-height: 1.2;
}

.kpi-primary .kpi-value {
  color: var(--el-color-primary);
}

.kpi-value small {
  font-size: 12px;
  font-weight: 400;
  color: #909399;
  margin-left: 4px;
}

</style>
