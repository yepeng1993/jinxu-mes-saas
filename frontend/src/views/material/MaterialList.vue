<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="关键字">
          <el-input
            v-model="filter.keyword"
            placeholder="编码/名称"
            clearable
            style="width: 200px"
          />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="filter.isPlate" placeholder="全部" clearable style="width: 140px">
            <el-option label="全部" :value="null" />
            <el-option label="板材" :value="true" />
            <el-option label="普通物料" :value="false" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <el-button type="success" :icon="Plus" @click="openForm()">新增</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 列表 -->
    <div v-loading="loading" class="page-list">
      <el-table :data="page?.records" stripe border>
        <el-table-column prop="materialCode" label="编码" width="120" />
        <el-table-column prop="materialName" label="名称" width="180" />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <span v-if="row.isPlate" class="plate-badge">板材</span>
            <span v-else>普通</span>
          </template>
        </el-table-column>
        <!-- 板材专属列 -->
        <el-table-column v-if="hasPlates" label="材质" prop="materialGrade" width="100" />
        <el-table-column v-if="hasPlates" label="厚×宽×长 (mm)" width="200">
          <template #default="{ row }">
            {{ row.thicknessMm }} × {{ row.widthMm }} × {{ row.lengthMm }}
          </template>
        </el-table-column>
        <el-table-column v-if="hasPlates" label="单张重量(kg)" width="130">
          <template #default="{ row }">
            {{ row.isPlate && row.sheetWeight != null ? Number(row.sheetWeight).toFixed(2) : '-' }}
          </template>
        </el-table-column>
        <el-table-column v-if="hasPlates" label="1吨=?张" width="110">
          <template #default="{ row }">
            {{ row.isPlate && row.tonToSheet != null ? Number(row.tonToSheet).toFixed(1) : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="unit" label="单位" width="70" />
        <el-table-column prop="spec" label="规格" show-overflow-tooltip />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="danger" @click="del(row)">删除</el-button>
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑物料' : '新增物料'" width="620px">
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="物料编码" prop="materialCode">
          <el-input v-model="form.materialCode" :disabled="isEdit" placeholder="如 MT-001" />
        </el-form-item>
        <el-form-item label="物料名称" prop="materialName">
          <el-input v-model="form.materialName" />
        </el-form-item>
        <el-form-item label="是否板材">
          <el-switch v-model="form.isPlate" @change="onPlateToggle" />
          <span v-if="form.isPlate" class="plate-badge" style="margin-left: 8px"
            >板材专属字段生效</span
          >
        </el-form-item>
        <template v-if="form.isPlate">
          <el-form-item label="材质" prop="materialGrade">
            <el-select v-model="form.materialGrade" placeholder="选择材质" style="width: 100%">
              <el-option label="Q235" value="Q235" />
              <el-option label="SPCC" value="SPCC" />
              <el-option label="DC01" value="DC01" />
              <el-option label="304不锈钢" value="304" />
              <el-option label="6061铝" value="6061" />
            </el-select>
          </el-form-item>
          <el-form-item label="厚度 (mm)" prop="thicknessMm">
            <el-input-number v-model="form.thicknessMm" :precision="3" :step="0.1" />
          </el-form-item>
          <el-form-item label="幅宽 (mm)" prop="widthMm">
            <el-input-number v-model="form.widthMm" :precision="2" :step="10" />
          </el-form-item>
          <el-form-item label="长度 (mm)" prop="lengthMm">
            <el-input-number v-model="form.lengthMm" :precision="2" :step="10" />
          </el-form-item>
          <el-form-item label="密度 (g/cm³)" prop="density">
            <el-input-number v-model="form.density" :precision="4" :step="0.01" />
            <span style="margin-left: 8px; color: #888; font-size: 12px">钢默认 7.85，铝 2.7</span>
          </el-form-item>
          <el-divider content-position="left">自动计算结果</el-divider>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="单张重量 (kg)">
              <el-tag v-if="preview.sheetWeight" type="primary">{{
                preview.sheetWeight.toFixed(3)
              }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="1吨 ≈ ?张">
              <el-tag v-if="preview.tonToSheet" type="success">{{
                preview.tonToSheet.toFixed(1)
              }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </template>
        <el-form-item label="库存单位">
          <el-input v-model="form.unit" placeholder="PCS" />
        </el-form-item>
        <el-form-item label="采购单位">
          <el-input v-model="form.purchaseUnit" placeholder="板材填 吨，普通填 个/件" />
        </el-form-item>
        <el-form-item label="安全库存" prop="safetyStock">
          <el-input-number v-model="form.safetyStock" :precision="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { materialApi } from '@/api'
import { optionalNumber, optionalCode } from '@/utils/validate'
import dayjs from 'dayjs'

const filter = reactive({ page: 1, pageSize: 20, keyword: '', isPlate: null })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const hasPlates = computed(() => page.value?.records?.some(r => r.isPlate))

const form = reactive({
  id: null,
  materialCode: '',
  materialName: '',
  isPlate: false,
  materialGrade: '',
  thicknessMm: null,
  widthMm: null,
  lengthMm: null,
  density: 7.85,
  unit: 'PCS',
  purchaseUnit: '',
  safetyStock: 0
})

// 板材换算实时预览
const preview = reactive({ sheetWeight: null, tonToSheet: null })
watch(
  () => [form.isPlate, form.thicknessMm, form.widthMm, form.lengthMm, form.density],
  () => {
    if (form.isPlate && form.thicknessMm && form.widthMm && form.lengthMm && form.density) {
      const w = (form.thicknessMm * form.widthMm * form.lengthMm * form.density) / 1_000_000
      preview.sheetWeight = w
      preview.tonToSheet = w > 0 ? 1000 / w : null
    } else {
      preview.sheetWeight = null
      preview.tonToSheet = null
    }
  },
  { deep: true }
)

const rules = {
  materialCode: [{ required: true, message: '编码必填' }, optionalCode()],
  materialName: [{ required: true, message: '名称必填' }],
  materialGrade: [optionalCode()],
  // 尺寸与密度：正数、最多 4 位小数（留空放行）
  thicknessMm: [optionalNumber({ min: 0, scale: 4 })],
  widthMm: [optionalNumber({ min: 0, scale: 4 })],
  lengthMm: [optionalNumber({ min: 0, scale: 4 })],
  density: [optionalNumber({ min: 0, scale: 4 })],
  // 安全库存：非负、0 位小数（留空放行）
  safetyStock: [optionalNumber({ min: 0, scale: 0 })]
}

async function load() {
  loading.value = true
  try {
    page.value = await materialApi.page(filter)
  } finally {
    loading.value = false
  }
}

function reset() {
  filter.keyword = ''
  filter.isPlate = null
  filter.page = 1
  load()
}

function openForm(row) {
  if (row) {
    Object.assign(form, row)
    // 后端 BigDecimal 以字符串返回，回填数值字段时显式转为 Number
    form.thicknessMm = row.thicknessMm != null ? Number(row.thicknessMm) : null
    form.widthMm = row.widthMm != null ? Number(row.widthMm) : null
    form.lengthMm = row.lengthMm != null ? Number(row.lengthMm) : null
    form.density = row.density != null ? Number(row.density) : 7.85
    form.safetyStock = row.safetyStock != null ? Number(row.safetyStock) : 0
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      materialCode: 'MT-' + dayjs().format('HHmmss'),
      materialName: '',
      isPlate: false,
      materialGrade: '',
      thicknessMm: null,
      widthMm: null,
      lengthMm: null,
      density: 7.85,
      unit: 'PCS',
      purchaseUnit: '',
      safetyStock: 0
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

function onPlateToggle() {
  if (!form.isPlate) {
    form.materialGrade = ''
    form.thicknessMm = null
    form.widthMm = null
    form.lengthMm = null
    form.density = 7.85
  }
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await materialApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm(`确定删除「${row.materialName}」？`, '提示', { type: 'warning' })
  await materialApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(load)
</script>
