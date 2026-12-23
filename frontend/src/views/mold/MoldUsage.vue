<template>
  <div>
    <!-- 筛选栏 -->
    <div class="page-filter">
      <el-form inline :model="filter">
        <el-form-item label="模具">
          <el-select
            v-model="filter.moldId"
            placeholder="全部"
            clearable
            filterable
            style="width: 220px"
          >
            <el-option
              v-for="m in moldOptions"
              :key="m.id"
              :label="`${m.moldCode} ${m.moldName}`"
              :value="m.id"
            />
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
        <el-table-column prop="moldName" label="模具" width="160" />
        <el-table-column label="关联工单" width="160">
          <template #default="{ row }">{{ row.orderNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="领用人" width="120">
          <template #default="{ row }">{{ row.userName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="checkOutAt" label="领用时间" width="180" />
        <el-table-column label="归还时间" width="180">
          <template #default="{ row }">
            <el-tag v-if="row.checkInAt" type="success">{{ row.checkInAt }}</el-tag>
            <el-tag v-else type="warning">未归还</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="strokeAdded" label="冲次增量" width="100" />
        <el-table-column prop="remark" label="备注" show-overflow-tooltip />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openForm(row)">编辑</el-button>
            <el-button link type="danger" @click="del(row)">删除</el-button>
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑领用记录' : '新增领用记录'"
      width="620px"
    >
      <el-form ref="formRef" :model="form" label-width="110px" :rules="rules">
        <el-form-item label="模具" prop="moldId">
          <el-select v-model="form.moldId" placeholder="选择模具" filterable style="width: 100%">
            <el-option
              v-for="m in moldOptions"
              :key="m.id"
              :label="`${m.moldCode} ${m.moldName}`"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="关联工单">
          <el-select
            v-model="form.orderId"
            placeholder="选择工单"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option v-for="o in orderOptions" :key="o.id" :label="o.orderNo" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="领用人">
          <el-select
            v-model="form.userId"
            placeholder="选择领用人"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.id"
              :label="u.realName || u.username"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="领用时间" prop="checkOutAt">
          <el-date-picker
            v-model="form.checkOutAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="归还时间" prop="checkInAt">
          <el-date-picker
            v-model="form.checkInAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="为空表示未归还"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="冲次增量" prop="strokeAdded">
          <el-input-number v-model="form.strokeAdded" :min="0" :step="100" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <DocDetailDrawer
      v-model="detailVisible"
      title="模具使用详情"
      :biz-type="FLOW_BIZ_TYPE.MOLD_USAGE"
      :biz-id="detailBizId"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Plus } from '@element-plus/icons-vue'
import { moldUsageApi, moldApi, productionOrderApi, userApi } from '@/api'
import DocDetailDrawer from '@/components/DocDetailDrawer.vue'
import { optionalNumber, dateNotBefore } from '@/utils/validate'
import { FLOW_BIZ_TYPE } from '@/constants/dict'
import dayjs from 'dayjs'

const filter = reactive({ page: 1, pageSize: 20, moldId: null })
const page = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref()
const saving = ref(false)
const moldOptions = ref([])
const orderOptions = ref([])
const userOptions = ref([])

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

const form = reactive({
  id: null,
  moldId: null,
  orderId: null,
  userId: null,
  checkOutAt: '',
  checkInAt: null,
  strokeAdded: 0,
  remark: ''
})

const rules = {
  moldId: [{ required: true, message: '请选择模具' }],
  checkOutAt: [{ required: true, message: '领用时间必填' }],
  // 冲次增量：非负整数（留空放行）
  strokeAdded: [optionalNumber({ min: 0, scale: 0 })],
  // 归还时间不得早于领用时间（留空放行）
  checkInAt: [dateNotBefore(() => form.checkOutAt, '领用时间')]
}

async function load() {
  loading.value = true
  try {
    page.value = await moldUsageApi.page(filter)
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  const [molds, orders] = await Promise.all([moldApi.options(), productionOrderApi.options()])
  moldOptions.value = molds || []
  orderOptions.value = orders || []
  try {
    const res = await userApi.page({ page: 1, pageSize: 200 })
    userOptions.value = res?.records || []
  } catch {
    userOptions.value = []
  }
}

function reset() {
  filter.moldId = null
  filter.page = 1
  load()
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      moldId: row.moldId,
      orderId: row.orderId,
      userId: row.userId,
      checkOutAt: row.checkOutAt,
      checkInAt: row.checkInAt,
      strokeAdded: row.strokeAdded,
      remark: row.remark
    })
    isEdit.value = true
  } else {
    Object.assign(form, {
      id: null,
      moldId: filter.moldId,
      orderId: null,
      userId: null,
      checkOutAt: dayjs().format('YYYY-MM-DD HH:mm:ss'),
      checkInAt: null,
      strokeAdded: 0,
      remark: ''
    })
    isEdit.value = false
  }
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    await moldUsageApi.save(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function del(row) {
  await ElMessageBox.confirm('确定删除该领用记录？', '提示', { type: 'warning' })
  await moldUsageApi.delete(row.id)
  ElMessage.success('删除成功')
  load()
}

onMounted(() => {
  loadOptions()
  load()
})
</script>
