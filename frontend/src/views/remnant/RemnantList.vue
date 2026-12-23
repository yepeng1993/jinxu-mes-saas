<template>
  <div>
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="余料编号/材质"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.status" placeholder="全部" clearable style="width: 120px">
            <el-option
              v-for="s in statusOptions"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button type="success" :icon="Plus" @click="openForm()">手动登记</el-button>
          <el-button type="warning" :icon="Aim" @click="openMatch()">智能选料</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div v-loading="loading" class="page-list">
      <el-alert
        v-if="filter.status !== REMNANT_STATUS.SCRAPPED"
        type="info"
        :closable="false"
        show-icon
        :title="availableStat"
        style="margin-bottom: 12px"
      />
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="remnantNo" label="余料编号" width="160" />
        <el-table-column label="自动/手动" width="100">
          <template #default="{ row }">
            <el-tag :type="row.isAutoGen ? 'primary' : 'info'">
              {{ row.isAutoGen ? '下料自动' : '手动登记' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="来源工单" width="140">
          <template #default="{ row }">
            <el-link type="primary">{{ row.sourceOrderNo || '-' }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="材质" prop="materialGrade" width="100" />
        <el-table-column label="剩余尺寸" width="200">
          <template #default="{ row }">
            厚{{ row.thicknessMm }}×宽{{ row.widthMm }}×长{{ row.lengthMm }}mm
          </template>
        </el-table-column>
        <el-table-column label="估算重量(kg)" prop="weightKg" width="130">
          <template #default="{ row }">{{
            row.weightKg != null ? Number(row.weightKg).toFixed(3) : '-'
          }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="remnantStatusTag(row.status)">{{
              remnantStatusText(row.status)
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="仓库" width="120">
          <template #default="{ row }">{{
            row.warehouseName || warehouseName(row.warehouseId)
          }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === REMNANT_STATUS.AVAILABLE"
              link
              type="primary"
              @click="openTransfer(row)"
              >转移库位</el-button
            >
            <el-button
              v-if="row.status === REMNANT_STATUS.AVAILABLE"
              link
              type="danger"
              @click="scrap(row)"
              >报废</el-button
            >
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        style="margin-top: 16px; justify-content: flex-end; display: flex"
        :current-page="filter.page"
        :page-size="filter.pageSize"
        :total="page?.total ?? 0"
        layout="total, prev, pager, next"
        @current-change="
          p => {
            filter.page = p
            load()
          }
        "
      />
    </div>

    <!-- 手动登记 -->
    <el-dialog v-model="dialogVisible" title="手动登记余料" width="500px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="原板材" prop="materialId" required>
          <el-select
            v-model="form.materialId"
            filterable
            placeholder="选择板材物料"
            style="width: 100%"
          >
            <el-option
              v-for="m in plateMaterials"
              :key="m.id"
              :label="`${m.materialCode} ${m.materialName}`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="来源工单">
          <el-select
            v-model="form.sourceOrderId"
            filterable
            clearable
            placeholder="可空，选择来源工单"
            style="width: 100%"
          >
            <el-option
              v-for="o in orders"
              :key="o.id"
              :label="`${o.orderNo} ${o.productNameSnapshot || ''}`"
              :value="o.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="剩余幅宽(mm)" prop="widthMm">
          <el-input-number v-model="form.widthMm" :precision="2" :min="0" />
        </el-form-item>
        <el-form-item label="剩余长度(mm)" prop="lengthMm">
          <el-input-number v-model="form.lengthMm" :precision="2" :min="0" />
        </el-form-item>
        <el-form-item label="存放仓库" prop="warehouseId" required>
          <el-select v-model="form.warehouseId" placeholder="选择仓库" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">登记</el-button>
      </template>
    </el-dialog>

    <!-- 转移库位 -->
    <el-dialog v-model="transferVisible" title="转移库位" width="420px">
      <el-form ref="transferFormRef" :model="transferForm" :rules="transferRules" label-width="90px">
        <el-form-item label="目标仓库" prop="warehouseId" required>
          <el-select v-model="transferForm.warehouseId" placeholder="选择仓库" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="库位ID">
          <el-input v-model="transferForm.locationId" placeholder="可空" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="transferVisible = false">取消</el-button>
        <el-button type="primary" @click="doTransfer">确定转移</el-button>
      </template>
    </el-dialog>

    <!-- 余料优先选料（智能选料） -->
    <el-dialog v-model="matchVisible" title="余料优先选料（智能选料）" width="940px">
      <el-form ref="matchFormRef" :model="matchForm" :rules="matchRules" inline label-width="100px">
        <el-form-item label="板材物料" prop="materialId">
          <el-select
            v-model="matchForm.materialId"
            filterable
            placeholder="选择板材物料"
            style="width: 220px"
            @change="matchResults = []"
          >
            <el-option
              v-for="m in plateMaterials"
              :key="m.id"
              :label="`${m.materialCode} ${m.materialName}`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="零件幅宽(mm)" prop="partWidthMm">
          <el-input-number
            v-model="matchForm.partWidthMm"
            :precision="2"
            :min="0"
            :controls="false"
            style="width: 120px"
          />
        </el-form-item>
        <el-form-item label="零件长度(mm)" prop="partLengthMm">
          <el-input-number
            v-model="matchForm.partLengthMm"
            :precision="2"
            :min="0"
            :controls="false"
            style="width: 120px"
          />
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input-number
            v-model="matchForm.quantity"
            :min="1"
            :step="1"
            :controls="false"
            style="width: 90px"
          />
        </el-form-item>
        <el-form-item label="允许90°旋转">
          <el-switch v-model="matchForm.allowRotate" @change="matchResults = []" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" :loading="matching" @click="doMatch"
            >开始选料</el-button
          >
        </el-form-item>
      </el-form>

      <el-table v-loading="matching" :data="matchResults" stripe border size="small">
        <el-table-column label="推荐" width="70" align="center">
          <template #default="{ $index }">
            <el-tag v-if="$index === 0" type="danger" effect="dark" size="small">推荐</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remnantNo" label="余料编号" width="150" />
        <el-table-column label="材质/厚度" width="130">
          <template #default="{ row }">
            {{ row.materialGrade || '-' }} / {{ row.thicknessMm != null ? row.thicknessMm + 'mm' : '-' }}
          </template>
        </el-table-column>
        <el-table-column label="可用尺寸(宽×长)" width="170">
          <template #default="{ row }">{{ row.widthMm }}×{{ row.lengthMm }}mm</template>
        </el-table-column>
        <el-table-column prop="fitQty" label="可切件数" width="90" align="center" />
        <el-table-column label="利用率" width="90" align="center">
          <template #default="{ row }">{{ row.utilization }}%</template>
        </el-table-column>
        <el-table-column label="仓库" width="120">
          <template #default="{ row }">{{ row.warehouseName || warehouseName(row.warehouseId) }}</template>
        </el-table-column>
        <el-table-column label="需旋转" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.needRotate ? 'warning' : 'info'" size="small">{{
              row.needRotate ? '是' : '否'
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="useRemnant(row)">领用</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty
        v-if="!matching && matchResults.length === 0"
        :image-size="80"
        description="请输入零件尺寸后点击「开始选料」"
      />
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="余料详情"
      :biz-type="FLOW_BIZ_TYPE.REMNANT"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Plus, Aim } from '@element-plus/icons-vue'
import { remnantApi, materialApi, basicApi, productionOrderApi, stockOutApi } from '@/api'
import { useQueryKeyword } from '@/utils/route-query'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalNumber, optionalPositive } from '@/utils/validate'
import {
  REMNANT_STATUS,
  REMNANT_STATUS_OPTIONS,
  FLOW_BIZ_TYPE,
  remnantStatusTag,
  remnantStatusText
} from '@/constants/dict'

const statusOptions = REMNANT_STATUS_OPTIONS
const filter = reactive({ page: 1, pageSize: 20, keyword: '', status: REMNANT_STATUS.AVAILABLE })
const page = ref(null)
const loading = ref(false)
const warehouses = ref([])
const plateMaterials = ref([])
const orders = ref([])

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const transferVisible = ref(false)
const transferFormRef = ref()
const transferForm = reactive({ remnantId: null, warehouseId: null, locationId: null })
const form = reactive({
  materialId: null,
  sourceOrderId: null,
  widthMm: null,
  lengthMm: null,
  warehouseId: null
})

// 智能选料状态
const matchVisible = ref(false)
const matching = ref(false)
const matchFormRef = ref()
const matchResults = ref([])
const matchForm = reactive({
  materialId: null,
  partWidthMm: null,
  partLengthMm: null,
  quantity: 1,
  allowRotate: true
})

const detailVisible = ref(false)
const detailBizId = ref(null)

/**
 * 打开详情抽屉（无明细，仅展示操作日志）
 * @param {object} row 当前行
 */
function openDetail(row) {
  detailBizId.value = row.id
  detailVisible.value = true
}

// 手动登记表单校验
const rules = {
  materialId: [{ required: true, message: '请选择原板材物料', trigger: 'change' }],
  widthMm: [
    { required: true, message: '请填写剩余幅宽', trigger: 'blur' },
    optionalNumber({ min: 0, scale: 2, message: '剩余幅宽应不小于 0，最多 2 位小数' })
  ],
  lengthMm: [
    { required: true, message: '请填写剩余长度', trigger: 'blur' },
    optionalNumber({ min: 0, scale: 2, message: '剩余长度应不小于 0，最多 2 位小数' })
  ],
  warehouseId: [{ required: true, message: '请选择存放仓库', trigger: 'change' }]
}

// 转移库位表单校验
const transferRules = {
  warehouseId: [{ required: true, message: '请选择目标仓库', trigger: 'change' }]
}

// 智能选料表单校验
const matchRules = {
  materialId: [{ required: true, message: '请选择板材物料', trigger: 'change' }],
  partWidthMm: [
    { required: true, message: '请填写零件幅宽', trigger: 'blur' },
    optionalPositive('零件幅宽应大于 0')
  ],
  partLengthMm: [
    { required: true, message: '请填写零件长度', trigger: 'blur' },
    optionalPositive('零件长度应大于 0')
  ],
  quantity: [{ required: true, message: '请填写数量', trigger: 'blur' }]
}

const availableStat = computed(() => {
  const records = page.value?.records || []
  const avail = records.filter(r => r.status === REMNANT_STATUS.AVAILABLE).length
  return `当前页可用余料 ${avail} 条 | 余料台账支持：领料直接选用 | 转移库位 | 报废处理 | 自动生成于工单下料`
})

function warehouseName(id) {
  return warehouses.value.find(w => w.id === id)?.warehouseName || (id ? `#${id}` : '-')
}

async function load() {
  loading.value = true
  try {
    page.value = await remnantApi.page(filter)
  } finally {
    loading.value = false
  }
}

function openForm() {
  Object.assign(form, {
    materialId: null,
    sourceOrderId: null,
    widthMm: null,
    lengthMm: null,
    warehouseId: null
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const payload = {
    materialId: form.materialId,
    sourceOrderId: form.sourceOrderId || null,
    widthMm: form.widthMm,
    lengthMm: form.lengthMm,
    warehouseId: form.warehouseId
  }
  saving.value = true
  try {
    await remnantApi.create(payload)
    ElMessage.success('登记成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openTransfer(row) {
  Object.assign(transferForm, { remnantId: row.id, warehouseId: row.warehouseId, locationId: null })
  transferVisible.value = true
}

async function doTransfer() {
  const valid = await transferFormRef.value?.validate().catch(() => false)
  if (!valid) return
  await remnantApi.transfer(
    transferForm.remnantId,
    transferForm.warehouseId,
    transferForm.locationId ? Number(transferForm.locationId) : null
  )
  ElMessage.success('已转移')
  transferVisible.value = false
  load()
}

async function scrap(row) {
  await ElMessageBox.confirm('确定报废该余料？', '提示', { type: 'warning' })
  await remnantApi.scrap(row.id)
  ElMessage.success('已报废')
  load()
}

// 打开智能选料对话框
function openMatch() {
  Object.assign(matchForm, {
    materialId: null,
    partWidthMm: null,
    partLengthMm: null,
    quantity: 1,
    allowRotate: true
  })
  matchResults.value = []
  matchVisible.value = true
}

// 执行选料（结果已由后端按「够用且最小」排序）
async function doMatch() {
  const valid = await matchFormRef.value?.validate().catch(() => false)
  if (!valid) return
  matching.value = true
  try {
    const list = await remnantApi.match({
      materialId: matchForm.materialId,
      partWidthMm: matchForm.partWidthMm,
      partLengthMm: matchForm.partLengthMm,
      quantity: matchForm.quantity,
      allowRotate: matchForm.allowRotate
    })
    matchResults.value = list || []
    if (matchResults.value.length === 0) {
      ElMessage.info('没有找到可容纳该零件的可用余料')
    }
  } finally {
    matching.value = false
  }
}

// 领用选中的余料（复用现有领料出库链路）
async function useRemnant(row) {
  if (!row.warehouseId) {
    ElMessage.warning('该余料未设置仓库，无法领用')
    return
  }
  const qty = Math.min(matchForm.quantity || 1, row.fitQty)
  try {
    await ElMessageBox.confirm(
      `确认领用余料【${row.remnantNo}】${qty} 张（该余料最多可切 ${row.fitQty} 件）？`,
      '领用确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await stockOutApi.create({
      warehouseId: row.warehouseId,
      remark: `余料优先选料领用 ${row.remnantNo}`,
      items: [{ materialId: row.materialId, remnantId: row.remnantId, quantity: qty }]
    })
  } catch {
    ElMessage.warning('直接领用失败，请在「领料出库」中手动选择该余料完成领用')
    return
  }
  ElMessage.success('领用成功')
  matchVisible.value = false
  load()
}

async function init() {
  const [ms, ws, os] = await Promise.all([
    materialApi.options({ isPlate: true }),
    basicApi.warehouses(),
    productionOrderApi.options()
  ])
  plateMaterials.value = ms || []
  warehouses.value = ws || []
  orders.value = os || []
  load()
}

// 通知跳转可能带余料条件（如 /inventory/remnant?keyword=YL-xxx），预填筛选框并过滤到该单据
useQueryKeyword(filter, load)

onMounted(init)
</script>
